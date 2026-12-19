package com.architecturalthinking.mediaos.control.extension;

/** Inert activation marker for the clamp control extension. */
final class ActivationProof {
    private static final String STATUS = "M03_READY";

    private ActivationProof() {
        throw new AssertionError("ActivationProof is not instantiable");
    }

    public static String status() {
        return STATUS;
    }
}
