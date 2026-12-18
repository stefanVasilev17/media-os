package com.architecturalthinking.mediaos.control;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.HexFormat;

/** Fixed, network-free Java exercise. Never accepts arbitrary source, paths or shell commands. */
public final class ControlFixture {
    public static final String BASE="public final class Clamp { public static int apply(int value) { return value; } }\n";
    public static final String BASE_SHA=sha(BASE);
    private ControlFixture(){}
    public static String source(int lower,int upper){
        if(lower < -10000||upper>10000||upper<=lower)throw new IllegalArgumentException("Invalid clamp interval");
        return "public final class Clamp { public static int apply(int value) { return Math.max("+lower+", Math.min("+upper+", value)); } }\n";
    }
    public static String tests(int lower,int upper){
        return """
            public final class ClampTest {
                public static void main(String[] args) {
                    check(Integer.MIN_VALUE, %d);
                    check(%d, %d);
                    check(%d, %d);
                    check(%d, %d);
                    check(Integer.MAX_VALUE, %d);
                    System.out.println("PASS 5");
                }
                static void check(int value,int expected) {
                    if(Clamp.apply(value)!=expected) throw new AssertionError("clamp invariant");
                }
            }
            """.formatted(lower,lower,lower,lower+(upper-lower)/2,lower+(upper-lower)/2,upper,upper,upper);
    }
    public static String sha(String text){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));}catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}}
}
