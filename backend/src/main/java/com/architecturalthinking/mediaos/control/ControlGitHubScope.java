package com.architecturalthinking.mediaos.control;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HexFormat;

final class ControlGitHubScope {
    private ControlGitHubScope() {}
    static boolean validBaseRef(String ref) {
        return ref != null && ref.length() <= 150 && !ref.contains("..") &&
                ref.matches("(feature|release)/[A-Za-z0-9][A-Za-z0-9._/-]*") &&
                !ref.endsWith("/") && !ref.contains("//") && Arrays.stream(ref.split("/")).noneMatch(x->x.startsWith(".") || x.endsWith(".lock"));
    }

    static boolean allowedPath(String path) {
        return allowedPath("java", path);
    }

    static boolean allowedPath(String role, String path) {
        if (!safePath(path) || role == null) return false;
        return switch (role) {
            case "java" -> path.matches("backend/src/(main|test)/java/com/architecturalthinking/mediaos/control/extension/[A-Z][A-Za-z0-9]{0,80}\\.java");
            case "test" -> path.matches("backend/src/test/java/com/architecturalthinking/mediaos/control/extension/[A-Z][A-Za-z0-9]{0,80}Test\\.java");
            case "frontend" -> path.matches("frontend/src/(pages|components|api|styles)/control-extension/[A-Za-z][A-Za-z0-9._-]{0,80}\\.(tsx|ts|css)")
                    || path.equals("frontend/src/pages/ControlCenterPage.tsx") || path.equals("frontend/src/styles/controlCenter.css");
            case "devops" -> path.matches("docs/mediaos-operations/[A-Za-z][A-Za-z0-9_-]{0,80}\\.md");
            case "remotion-engineering" -> path.matches("remotion-engine/src/components/control-extension/[A-Za-z][A-Za-z0-9_-]{0,80}\\.tsx");
            default -> false;
        };
    }

    static boolean canPropose(String role) {
        return role != null && java.util.Set.of("java", "test", "frontend", "devops", "remotion-engineering").contains(role);
    }

    static boolean safePath(String path) {
        return path != null && path.length() <= 240 && path.matches("[A-Za-z0-9_][A-Za-z0-9._/-]*")
                && !path.contains("..") && !path.contains("//") && !path.endsWith("/")
                && Arrays.stream(path.split("/")).noneMatch(x -> x.startsWith("."));
    }

    static boolean readablePath(String path) {
        return safePath(path) && (path.matches("backend/src/(main|test)/java/[A-Za-z0-9_/-]+\\.java")
                || path.matches("frontend/src/[A-Za-z0-9_./-]+\\.(ts|tsx|css)")
                || path.matches("remotion-engine/src/[A-Za-z0-9_./-]+\\.(ts|tsx|mjs)")
                || path.matches("docs/[A-Za-z0-9_./-]+\\.md"));
    }

    static java.util.List<String> sourcePaths(String instruction) {
        var paths = new java.util.LinkedHashSet<String>();
        for (String line : instruction.split("\\R")) {
            if (!line.startsWith("SOURCE:")) continue;
            String path = line.substring(7).trim();
            if (!readablePath(path) || !paths.add(path) || paths.size() > 3)
                throw new IllegalArgumentException("Invalid or excessive source paths.");
        }
        return java.util.List.copyOf(paths);
    }

    static boolean canReplace(String role, String path) {
        return allowedPath(role,path);
    }

    static String railwayService(String context, String url) {
        if(context==null || url==null)return null;
        String id = switch(context) {
            case "MediaOS - media-os-backend" -> "d28a8117-8fe2-4e9d-93ee-ebf936d053b9";
            case "MediaOS - media-os-render-worker" -> "e78e8e8d-9ad7-4307-aae0-e08037c30134";
            default -> null;
        };
        return id!=null && url.matches("https://railway\\.com/project/a2b47ba1-385e-4410-93ee-b2198492b724/service/"+id+"\\?id=[0-9a-f-]{36}&environmentId=ffce6002-aa51-4a11-a23f-73c9a05d3cb1") ? context.substring(10) : null;
    }

    static String blobSha(String content) {
        try {
            byte[] bytes=content.getBytes(StandardCharsets.UTF_8);
            var digest=java.security.MessageDigest.getInstance("SHA-1");
            digest.update(("blob "+bytes.length+"\0").getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest.digest(bytes));
        }catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }

}
