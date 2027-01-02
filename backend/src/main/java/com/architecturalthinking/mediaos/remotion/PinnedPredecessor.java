package com.architecturalthinking.mediaos.remotion;

import com.architecturalthinking.mediaos.workflow.Ep0072Shot02Timing;
import com.architecturalthinking.mediaos.workflow.Ep0072Shot03Timing;
import com.architecturalthinking.mediaos.workflow.Ep0072Shot04Timing;

import java.util.Map;
import java.util.UUID;

/**
 * Exact Director-LOCKED render that the first frame of a dedicated SHOT continues from.
 * Null means that the value was never pinned for this SHOT.
 */
record PinnedPredecessor(String sourceCommit, UUID renderId, Integer frames, Long bytes,
                         String videoSha, String pngSha) {
    private static final PinnedPredecessor UNPINNED = new PinnedPredecessor(null, null, null, null, null, null);

    private static final Map<String, PinnedPredecessor> BY_SHOT = Map.ofEntries(
            Map.entry("ep004-shot03", pin("714d7c31affb84793780eee42bc5062387b069a7", null, 2124)),
            Map.entry("ep004-shot06", pin("1766ff8391b81c928acae0578cfebcae73d7a1b1", "38162e2a-3bc2-4c07-80d8-fa445cdc5e8d", 2573)),
            Map.entry("ep004-shot07", pin("cf0945e58f4e420c744d0006b665d9bc7edff97d", "2b68bda7-8f0d-471f-a2d5-78e5765ac63e", 2373)),
            Map.entry("ep004-shot08", pin("232fb7ef9dbcfa2e2d8c3d9e326660ea2a17be56", "c51cbbda-f832-4c46-8a37-cc3116f50e1f", 2606)),
            Map.entry("ep004-shot09", pin("702da20aeaac0b60b12048395d61287d57796bda", "a6625262-8567-4d14-993e-6d83816b2272", 2719)),
            Map.entry("ep004-shot10", pin("85efc3127dc9e40accbee0bea44e9309395e64bb", "e9a8aa58-61e3-4739-a4c1-32efd13d5426", 2457)),
            Map.entry("ep004-shot11", pin("636e13f05dd26184c88ad13e15e827aa3dc31aff", "bc8ff415-a943-447c-a883-25751462d8a9", 2059)),
            Map.entry("ep004-shot12", pin("61bc9e27b686201fdd8102b009d7cc33ed89ef16", "a20700eb-ed28-4136-a26c-d25554e53cd5", 2637)),
            Map.entry("ep004-shot13", pin("00d06593da7c6d8893618f2d90daaba0a3de725f", "9728581f-632b-421f-b004-f96281b00569", 2613)),
            Map.entry("ep004-shot14", pin("c97825b00ccdfec07a41737999def2e4c87feb24", "c9eb0abc-ef56-42c7-8733-b47be4122384", 2078)),
            Map.entry("ep004-shot15", pin("e1158d874c63205bffb55e4ea6e0e011e667ea75", "404832c1-0b7d-4de7-a95b-1971445d9a4d", 2018)),
            Map.entry("ep005-shot02", pin("ef7e1167b4ed00ad551c92fa502be79664ec0e6f", "9e9acdd9-7250-4bfe-85b9-7dbd880de694", 1675)),
            Map.entry("ep005-shot03", pin("989250d7e3bec7bdc35598b75ab77cdc92ea6e06", "a0b1c5cc-9c52-42b5-bc35-ca58d7df5076", 1649)),
            Map.entry("ep005-shot04", pin("88ff029cfcf6d63f425e20c46aa5b08c914fa58e", "91c7c539-3d98-4462-b1f3-8cbc2930e52e", 1740)),
            Map.entry("ep005-shot05", pin("ccdc01ac2558da2d288091d5441769df849e0136", "b3962798-aee2-41f1-9dda-9ff10394424e", 1970)),
            Map.entry("ep005-shot06", pin("0634a96bb1e57a99bbc043d2c8835e7585555701", "70d0641e-df98-4c7a-933c-3d342ccdecfb", 1745)),
            Map.entry("ep005-shot07", pin("c321d8a97335b76d387a892413ccc8b32ff58539", "0fe022bd-4142-4ddd-8069-4bba604b7d5f", 1728)),
            Map.entry("ep005-shot08", new PinnedPredecessor("ae4d3cfabad2c6e813b044b1bd4bf3a3c23473f1",
                    UUID.fromString("c53ac399-d60b-4a1c-aa2e-429c06fd6688"), 1730, 6_405_303L, null, null)),
            Map.entry("ep005-shot09", pin("9948c3e1d228a1c9dc0cde62d81b477d9732fe55", null, null)),
            Map.entry("ep005-shot10", pin("b45162d77c6cad4781a664ae06202a044013ba8f", null, null)),
            Map.entry("ep005-shot11", pin("3e7009e708193b0eb8fd50ba935b2dd44a8a18eb", null, null)),
            Map.entry("ep005-shot12", pin("428bee6dcab2f5995def651562e2726806a55810", null, null)),
            Map.entry("ep007-shot02", pin("cb2585de3de7fe518d855da2477dfbd83c154e21", "5938d36f-14c2-4baa-af4b-9127a9ddab14", 1133)),
            Map.entry("ep007-shot03", pin("c75e250899ecf8d6963bada1ea57a972d6b4ced5", null, null)),
            Map.entry("ep007-shot04", pin("fd23437de4d2c0acaf7823c0062ee03f1ceb0f22", null, 1539)),
            Map.entry("ep007-shot05", pin("bfefc24ac2831558f87392a5fb5f33345ca7b1ea", null, null)),
            Map.entry("ep007-shot06", pin("b20d9386b269049c673ac2051236d3ccc13f55f8", null, null)),
            Map.entry("ep0072-shot02", pin(Ep0072Shot02Timing.PREVIOUS_COMMIT, Ep0072Shot02Timing.PREVIOUS_RENDER, 929)),
            Map.entry("ep0072-shot03", new PinnedPredecessor(Ep0072Shot03Timing.PREVIOUS_COMMIT,
                    UUID.fromString(Ep0072Shot03Timing.PREVIOUS_RENDER), 1594, 6_781_914L,
                    Ep0072Shot03Timing.PREVIOUS_VIDEO_SHA, Ep0072Shot03Timing.PREVIOUS_PNG_SHA)),
            Map.entry("ep0072-shot04", new PinnedPredecessor(Ep0072Shot04Timing.PREVIOUS_COMMIT,
                    UUID.fromString(Ep0072Shot04Timing.PREVIOUS_RENDER), 846, 2_044_877L,
                    Ep0072Shot04Timing.PREVIOUS_VIDEO_SHA, Ep0072Shot04Timing.PREVIOUS_PNG_SHA)));

    private static PinnedPredecessor pin(String sourceCommit, String renderId, Integer frames) {
        return new PinnedPredecessor(sourceCommit, renderId == null ? null : UUID.fromString(renderId),
                frames, null, null, null);
    }

    static PinnedPredecessor of(DedicatedShot shot) {
        return BY_SHOT.getOrDefault(shot.slug(), UNPINNED);
    }
}
