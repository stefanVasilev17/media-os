package com.architecturalthinking.mediaos.control;

import java.util.UUID;

/** Exact persisted shot-key formats. Never normalize a key across scene scopes. */
final class StudioSceneIdentity {
    private StudioSceneIdentity() {}

    static boolean valid(UUID packageId, UUID episodeId, String shot) {
        if (shot == null || (packageId == null) == (episodeId == null)) return false;
        return packageId != null
            ? shot.matches("SHOT[0-9]{2,4}")
            : shot.matches("SHOT [0-9]{2,3}");
    }
}
