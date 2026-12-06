package com.architecturalthinking.mediaos.orchestration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** Standalone JDK21/local Git experiment. No GitHub, network, credentials or application database. */
public final class GitCreateOnlyClaimSmoke {
    private static final String ABSENT = "0".repeat(40);
    private static int assertions;
    private record Command(int exit, String output) {}
    private record Attempt(int index, String commit, int exit) {}

    public static void main(String[] args) throws Exception {
        assertions = 0;
        Path directory = Files.createTempDirectory("mediaos-local-claim-");
        try {
            Path repo = directory.resolve("isolated.git");
            check(git(directory, "init", "--bare", "--object-format=sha1", repo.toString()).exit() == 0, "init");
            check(git(repo, "config", "user.name", "Synthetic test").exit() == 0, "author");
            check(git(repo, "config", "user.email", "fixture@example.invalid").exit() == 0, "email");
            String tree = ok(git(repo, "mktree"));
            String base = ok(git(repo, "commit-tree", tree, "-m", "Synthetic base"));
            check(git(repo, "update-ref", "refs/heads/main", base, ABSENT).exit() == 0, "base");
            for (int round = 0; round < 8; round++) {
                String ref = "refs/heads/claim/synthetic-" + round;
                List<String> commits = new ArrayList<>();
                for (int i = 0; i < 16; i++) {
                    commits.add(ok(git(repo, "commit-tree", tree, "-p", base,
                            "-m", "Synthetic claim " + round + ":" + i)));
                }
                check(commits.stream().distinct().count() == 16, "distinct invocation identities");
                var barrier = new CountDownLatch(1);
                var attempts = new ArrayList<Attempt>();
                try (var pool = Executors.newFixedThreadPool(16)) {
                    var futures = new ArrayList<java.util.concurrent.Future<Attempt>>();
                    for (int i = 0; i < commits.size(); i++) {
                        int index = i;
                        futures.add(pool.submit(() -> {
                            barrier.await();
                            String commit = commits.get(index);
                            return new Attempt(index, commit, git(repo, "update-ref", ref, commit, ABSENT).exit());
                        }));
                    }
                    barrier.countDown();
                    for (var future : futures) attempts.add(future.get(20, TimeUnit.SECONDS));
                }
                var winners = attempts.stream().filter(a -> a.exit() == 0).toList();
                check(winners.size() == 1, "exactly one successful create-only operation");
                Attempt winner = winners.getFirst();
                check(ok(git(repo, "rev-parse", ref)).equals(winner.commit()), "winner readback");
                for (Attempt loser : attempts) {
                    if (loser.index() != winner.index()) {
                        check(loser.exit() != 0, "loser denied");
                        check(git(repo, "update-ref", ref, loser.commit(), ABSENT).exit() != 0, "loser replay denied");
                    }
                }
                check(git(repo, "update-ref", ref, winner.commit(), ABSENT).exit() != 0, "winner replay is not new grant");
                check(ok(git(repo, "rev-parse", ref)).equals(winner.commit()), "claim ref unchanged");
                check(ok(git(repo, "rev-parse", "refs/heads/main")).equals(base), "base unchanged");
            }
            check(ok(git(repo, "for-each-ref", "--format=%(refname)", "refs/heads/claim/")).lines().count() == 8,
                    "only eight deterministic claim refs");
            check(ok(git(repo, "remote")).isEmpty(), "no remote configured");
            System.out.println("GitCreateOnlyClaimSmoke: " + assertions + "/" + assertions
                    + " PASS; 8 rounds x 16 contenders; exactly one local winner per round");
        } finally {
            try (var paths = Files.walk(directory)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
            }
        }
    }

    private static Command git(Path cwd, String... args) throws IOException, InterruptedException {
        var command = new ArrayList<String>();
        command.add("git");
        command.addAll(List.of(args));
        var builder = new ProcessBuilder(command).directory(cwd.toFile()).redirectErrorStream(true);
        builder.environment().keySet().removeIf(key -> key.startsWith("GIT_"));
        builder.environment().put("GIT_CONFIG_NOSYSTEM", "1");
        builder.environment().put("GIT_CONFIG_GLOBAL", "/dev/null");
        var process = builder.start();
        process.getOutputStream().close();
        if (!process.waitFor(10, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            throw new IOException("Local Git command timed out");
        }
        return new Command(process.exitValue(), new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip());
    }

    private static String ok(Command command) {
        check(command.exit() == 0, "local Git command succeeded");
        return command.output();
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
        assertions++;
    }
}
