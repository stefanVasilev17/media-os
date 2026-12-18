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
        return path != null && path.matches("backend/src/(main|test)/java/com/architecturalthinking/mediaos/control/extension/[A-Z][A-Za-z0-9]{0,80}\\.java");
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
