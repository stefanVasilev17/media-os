package com.architecturalthinking.mediaos.system;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/** Internal action identity, not authorization. Avoids ProductionMemoryService's 100-character truncation. */
public final class OptionBAuditAction {
    private static final String UUID_PATTERN="[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}";
    private static final Pattern VERTICAL=Pattern.compile("^/api/v1/episode-packages/("+UUID_PATTERN+")/reels/("+UUID_PATTERN+")/vertical/package$");
    private OptionBAuditAction(){}
    public record Target(UUID packageId,UUID reelId){}
    public static Optional<Target> verticalPackage(String method,String path){
        if(!"POST".equals(method)||path==null)return Optional.empty();
        var m=VERTICAL.matcher(path);
        return m.matches()?Optional.of(new Target(UUID.fromString(m.group(1)),UUID.fromString(m.group(2)))):Optional.empty();
    }
    public static String verticalPackageKey(UUID packageId,UUID reelId){
        String material="MEDIAOS_OPTION_B_VERTICAL_PACKAGE_V1|POST|"+Objects.requireNonNull(packageId)+"|"+Objects.requireNonNull(reelId);
        try{return "OPTION_B_VERTICAL_PACKAGE_V1_"+HexFormat.of().withUpperCase().formatHex(MessageDigest.getInstance("SHA-256").digest(material.getBytes(StandardCharsets.UTF_8)));}
        catch(NoSuchAlgorithmException impossible){throw new IllegalStateException(impossible);}
    }
}
