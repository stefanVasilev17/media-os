package com.architecturalthinking.mediaos.system;

import java.util.regex.Pattern;

/**
 * Unfinished episodes the Director retired on 02.01.2027. Their saved videos and voices stay private and playable for
 * the owner, but nothing lists, renders or locks them any more.
 */
public final class RetiredEpisodes {
    /** For {@code episode_key not in (...)}. */
    public static final String SQL_LIST = "('EP006','EP007','EP0072')";
    private static final Pattern KEY = Pattern.compile("EP00(6|7|72)");
    private static final Pattern COMPOSITION = Pattern.compile("EP00(6|7|72)-.+");

    private RetiredEpisodes() {}

    public static boolean contains(String episodeKey) {
        return episodeKey != null && KEY.matcher(episodeKey).matches();
    }

    public static boolean ownsComposition(String compositionId) {
        return compositionId != null && COMPOSITION.matcher(compositionId).matches();
    }
}
