package com.architecturalthinking.mediaos.remotion;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What a Director-reviewed SHOT must bring before it may enter the paid render queue: pinned values, values of a
 * given shape, and values that only have to be present. CPU approval is always required.
 */
record PreviewContract(String composition, String refusal, Map<String, String> pinned, List<Shape> shapes,
                       Set<String> required) {
    record Shape(String property, Pattern pattern) {}

    private static final Shape RENDER_ID = new Shape("previousRenderId", Pattern.compile("[a-f0-9-]{36}"));
    private static final Shape VIDEO_SHA = new Shape("previousVideoSha256", Pattern.compile("[a-f0-9]{64}"));

    static final Map<String, PreviewContract> ALL = Stream.of(
            new PreviewContract("EP004-SHOT01-ORDINARY-WORKDAY-V1-VISUAL",
                    "EP004 Director-selected real Take, exact cues and CPU approval required.",
                    Map.of(),
                    List.of(),
                    Set.of("voiceTakeId", "cueFrames")),
            new PreviewContract("EP004-SHOT02-TWO-GATEWAYS-V1-VISUAL",
                    "EP004 SHOT02 exact Director-approved voice, authentic cues, original story and bounded CPU approval are required.",
                    Map.of("shotKey", "SHOT02"),
                    List.of(),
                    Set.of("voiceTakeId", "verifiedCues", "visualBeats")),
            new PreviewContract("EP004-SHOT03-LIVING-GATEWAYS-V1-VISUAL",
                    "SHOT03 requires approved Take, 60-frame original audio cues, exact SHOT02 MP4 and audited CPU approval.",
                    Map.of("episodeKey", "EP004", "shotKey", "SHOT03"),
                    List.of(),
                    Set.of(
                            "voiceTakeId", "verifiedCues", "visualBeats", "previousVideoSha256",
                            "previousShot02Props", "novemberFrame", "backwardFrame", "renderRequestId")),
            new PreviewContract("EP004-SHOT04-CONTINUOUS-GATEWAYS-V1-VISUAL",
                    "SHOT04 requires the exact locked SHOT03, approved current Take, 72-frame voice delay and Director CPU approval.",
                    Map.of("episodeKey", "EP004", "shotKey", "SHOT04"),
                    List.of(),
                    Set.of(
                            "voiceTakeId", "verifiedCues", "visualBeats", "previousVideoSha256", "breathFrames",
                            "renderRequestId")),
            new PreviewContract("EP004-SHOT05-LIVING-ROUTE-CAUSALITY-V1-VISUAL",
                    "SHOT05 requires exact Director-locked SHOT04 original props, selected current Take and 72-frame authentic voice timing.",
                    Map.of("episodeKey", "EP004", "shotKey", "SHOT05"),
                    List.of(),
                    Set.of(
                            "voiceTakeId", "verifiedCues", "visualBeats", "previousVideoSha256",
                            "previousShot04Props", "previousWorldStartFrame", "breathFrames", "renderRequestId")),
            new PreviewContract("EP004-SHOT06-SERVER-FLEET-V1-VISUAL",
                    "SHOT06 requires exact Director-locked SHOT05 original props, selected current Take and 72-frame authentic voice timing.",
                    Map.of(
                            "episodeKey", "EP004", "shotKey", "SHOT06",
                            "previousRenderId", "38162e2a-3bc2-4c07-80d8-fa445cdc5e8d",
                            "previousSourceCommit", "1766ff8391b81c928acae0578cfebcae73d7a1b1"),
                    List.of(),
                    Set.of(
                            "voiceTakeId", "voiceAudioSha256", "voiceAudioBytes", "verifiedCues", "visualBeats",
                            "previousVideoSha256", "previousShot05Props", "previousWorldStartFrame", "breathFrames",
                            "renderRequestId")),
            new PreviewContract("EP004-SHOT07-CASCADING-FAILURE-V1-VISUAL",
                    "SHOT07 requires exact Director-locked SHOT06 original props, selected current Take and 72-frame authentic voice timing.",
                    Map.of(
                            "episodeKey", "EP004", "shotKey", "SHOT07",
                            "previousRenderId", "2b68bda7-8f0d-471f-a2d5-78e5765ac63e",
                            "previousSourceCommit", "cf0945e58f4e420c744d0006b665d9bc7edff97d"),
                    List.of(),
                    chained("previousShot06Props")),
            new PreviewContract("EP004-SHOT08-REGIONAL-CONTAINMENT-V1-VISUAL",
                    "SHOT08 requires exact Director-locked SHOT07 original props, selected current Take and 72-frame authentic voice timing.",
                    Map.of(
                            "episodeKey", "EP004", "shotKey", "SHOT08",
                            "previousRenderId", "c51cbbda-f832-4c46-8a37-cc3116f50e1f",
                            "previousSourceCommit", "232fb7ef9dbcfa2e2d8c3d9e326660ea2a17be56"),
                    List.of(),
                    chained("previousShot07Props")),
            new PreviewContract("EP004-SHOT09-HEALTH-VS-READINESS-V1-VISUAL",
                    "SHOT09 requires exact Director-locked SHOT08 original props, selected current Take and 72-frame authentic voice timing.",
                    Map.of(
                            "episodeKey", "EP004", "shotKey", "SHOT09",
                            "previousRenderId", "a6625262-8567-4d14-993e-6d83816b2272",
                            "previousSourceCommit", "702da20aeaac0b60b12048395d61287d57796bda"),
                    List.of(),
                    chained("previousShot08Props")),
            new PreviewContract("EP004-SHOT10-CONTROLLED-RECOVERY-V1-VISUAL",
                    "SHOT10 requires exact Director-locked SHOT09 original props, selected current Take and 72-frame authentic voice timing.",
                    Map.of(
                            "episodeKey", "EP004", "shotKey", "SHOT10",
                            "previousRenderId", "e9a8aa58-61e3-4739-a4c1-32efd13d5426",
                            "previousSourceCommit", "85efc3127dc9e40accbee0bea44e9309395e64bb"),
                    List.of(),
                    chained("previousShot09Props")),
            new PreviewContract("EP004-SHOT11-INCIDENT-CLOCK-V1-VISUAL",
                    "SHOT11 requires exact Director-locked SHOT10 original props, selected current Take and 72-frame authentic voice timing.",
                    Map.of(
                            "episodeKey", "EP004", "shotKey", "SHOT11",
                            "previousRenderId", "bc8ff415-a943-447c-a883-25751462d8a9",
                            "previousSourceCommit", "636e13f05dd26184c88ad13e15e827aa3dc31aff"),
                    List.of(),
                    chained("previousShot10Props")),
            new PreviewContract("EP004-SHOT12-CONTROLLED-RESTORATION-V1-VISUAL",
                    "SHOT12 requires exact Director-locked SHOT11 original props, selected current Take and 72-frame authentic voice timing.",
                    Map.of(
                            "episodeKey", "EP004", "shotKey", "SHOT12",
                            "previousRenderId", "a20700eb-ed28-4136-a26c-d25554e53cd5",
                            "previousSourceCommit", "61bc9e27b686201fdd8102b009d7cc33ed89ef16"),
                    List.of(),
                    chained("previousShot11Props")),
            new PreviewContract("EP004-SHOT13-RESILIENT-DESIGN-V1-VISUAL",
                    "SHOT13 requires exact Director-locked SHOT12 original props, selected current Take and 72-frame authentic voice timing.",
                    Map.of(
                            "episodeKey", "EP004", "shotKey", "SHOT13",
                            "previousRenderId", "9728581f-632b-421f-b004-f96281b00569",
                            "previousSourceCommit", "00d06593da7c6d8893618f2d90daaba0a3de725f"),
                    List.of(),
                    chained("previousShot12Props")),
            new PreviewContract("EP004-SHOT14-ARCHITECTURE-PARADOX-V1-VISUAL",
                    "SHOT14 requires exact Director-locked SHOT13 original props, selected current Take and 72-frame authentic voice timing.",
                    Map.of(
                            "episodeKey", "EP004", "shotKey", "SHOT14",
                            "previousRenderId", "c9eb0abc-ef56-42c7-8733-b47be4122384",
                            "previousSourceCommit", "c97825b00ccdfec07a41737999def2e4c87feb24"),
                    List.of(),
                    chained("previousShot13Props")),
            new PreviewContract("EP004-SHOT15-HUMAN-CONSEQUENCE-V1-VISUAL",
                    "SHOT15 requires exact Director-locked SHOT14 original props, selected current Take and 72-frame authentic voice timing.",
                    Map.of(
                            "episodeKey", "EP004", "shotKey", "SHOT15",
                            "previousRenderId", "404832c1-0b7d-4de7-a95b-1971445d9a4d",
                            "previousSourceCommit", "e1158d874c63205bffb55e4ea6e0e011e667ea75"),
                    List.of(),
                    chained("previousShot14Props")),
            new PreviewContract("EP005-SHOT01-GTA-TRAFFIC-SHOCK-V1-VISUAL",
                    "EP005 Director-selected real Take, exact cues and CPU approval required.",
                    Map.of(),
                    List.of(),
                    Set.of("voiceTakeId", "cueFrames")),
            new PreviewContract("EP005-SHOT02-ENGINEERING-TIME-V1-VISUAL",
                    "EP005 Director-selected real Take, exact cues and CPU approval required.",
                    Map.of(
                            "previousRenderId", "9e9acdd9-7250-4bfe-85b9-7dbd880de694",
                            "previousSourceCommit", "ef7e1167b4ed00ad551c92fa502be79664ec0e6f"),
                    List.of(VIDEO_SHA),
                    Set.of("voiceTakeId", "cueFrames")),
            new PreviewContract("EP005-SHOT03-COLD-CACHE-V1-VISUAL",
                    "EP005 Director-selected real Take, exact cues and CPU approval required.",
                    Map.of(
                            "previousRenderId", "a0b1c5cc-9c52-42b5-bc35-ca58d7df5076",
                            "previousSourceCommit", "989250d7e3bec7bdc35598b75ab77cdc92ea6e06"),
                    List.of(VIDEO_SHA),
                    Set.of("voiceTakeId", "cueFrames")),
            new PreviewContract("EP005-SHOT04-DUPLICATE-WORK-V1-VISUAL",
                    "EP005 Director-selected real Take, exact cues and CPU approval required.",
                    Map.of(
                            "previousRenderId", "91c7c539-3d98-4462-b1f3-8cbc2930e52e",
                            "previousSourceCommit", "88ff029cfcf6d63f425e20c46aa5b08c914fa58e"),
                    List.of(VIDEO_SHA),
                    Set.of("voiceTakeId", "cueFrames")),
            new PreviewContract("EP005-SHOT05-RIGHT-TO-DOWNLOAD-V1-VISUAL",
                    "EP005 Director-selected real Take, exact cues and CPU approval required.",
                    Map.of(
                            "previousRenderId", "b3962798-aee2-41f1-9dda-9ff10394424e",
                            "previousSourceCommit", "ccdc01ac2558da2d288091d5441769df849e0136"),
                    List.of(VIDEO_SHA),
                    Set.of("voiceTakeId", "cueFrames")),
            new PreviewContract("EP005-SHOT06-CACHE-KEY-TRAP-V1-VISUAL",
                    "EP005 Director-selected real Take, exact cues and CPU approval required.",
                    Map.of(
                            "previousRenderId", "70d0641e-df98-4c7a-933c-3d342ccdecfb",
                            "previousSourceCommit", "0634a96bb1e57a99bbc043d2c8835e7585555701"),
                    List.of(VIDEO_SHA),
                    Set.of("voiceTakeId", "cueFrames")),
            new PreviewContract("EP005-SHOT07-DOWNLOADING-IN-PIECES-V1-VISUAL",
                    "EP005 Director-selected real Take, exact cues and CPU approval required.",
                    Map.of(
                            "previousRenderId", "0fe022bd-4142-4ddd-8069-4bba604b7d5f",
                            "previousSourceCommit", "c321d8a97335b76d387a892413ccc8b32ff58539"),
                    List.of(VIDEO_SHA),
                    Set.of("voiceTakeId", "cueFrames")),
            new PreviewContract("EP005-SHOT08-MULTI-REGION-RELEASE-V1-VISUAL",
                    "EP005 Director-selected real Take, exact cues and CPU approval required.",
                    Map.of(
                            "previousRenderId", "c53ac399-d60b-4a1c-aa2e-429c06fd6688",
                            "previousSourceCommit", "ae4d3cfabad2c6e813b044b1bd4bf3a3c23473f1"),
                    List.of(VIDEO_SHA),
                    Set.of("voiceTakeId", "cueFrames")),
            new PreviewContract("EP005-SHOT09-FAILOVER-CORRECT-DESTINATION-V1-VISUAL",
                    "EP005 Director-selected real Take, exact cues and CPU approval required.",
                    Map.of("previousSourceCommit", "9948c3e1d228a1c9dc0cde62d81b477d9732fe55"),
                    List.of(RENDER_ID, VIDEO_SHA),
                    Set.of(
                            "voiceTakeId", "cueFrames", "previousReceipt", "previousFrameCount",
                            "previousLastEncodedFrame")),
            new PreviewContract("EP005-SHOT10-BYTE-HIT-RATIO-V1-VISUAL",
                    "EP005 Director-selected real Take, exact cues and CPU approval required.",
                    Map.of("previousSourceCommit", "b45162d77c6cad4781a664ae06202a044013ba8f"),
                    List.of(RENDER_ID, VIDEO_SHA),
                    Set.of(
                            "voiceTakeId", "cueFrames", "previousReceipt", "previousFrameCount",
                            "previousLastEncodedFrame")),
            new PreviewContract("EP005-SHOT11-DELIVERY-COST-V1-VISUAL",
                    "EP005 Director-selected real Take, exact cues and CPU approval required.",
                    Map.of("previousSourceCommit", "3e7009e708193b0eb8fd50ba935b2dd44a8a18eb"),
                    List.of(RENDER_ID, VIDEO_SHA),
                    Set.of(
                            "voiceTakeId", "cueFrames", "previousReceipt", "previousFrameCount",
                            "previousLastEncodedFrame")),
            new PreviewContract("EP005-SHOT12-REUSE-FINALE-V1-VISUAL",
                    "EP005 Director-selected real Take, exact cues and CPU approval required.",
                    Map.of("previousSourceCommit", "428bee6dcab2f5995def651562e2726806a55810"),
                    List.of(RENDER_ID, VIDEO_SHA),
                    Set.of(
                            "voiceTakeId", "cueFrames", "previousReceipt", "previousFrameCount",
                            "previousLastEncodedFrame")),
            new PreviewContract("EP006-SHOT01-HUMAN-ACTION-V1-VISUAL",
                    "EP006 exact approved input required.",
                    Map.of(),
                    List.of(),
                    Set.of("voiceTakeId", "audioSha256", "cueFrames")),
            new PreviewContract("EP007-SHOT01-RSA-TRUST-V1-VISUAL",
                    "EP007 exact approved input required.",
                    Map.of(),
                    List.of(),
                    Set.of("voiceTakeId", "audioSha256", "cueFrames")),
            new PreviewContract("EP007-SHOT02-ENCRYPTION-CORRIDOR-V1-VISUAL",
                    "EP007 exact approved input required.",
                    Map.of(),
                    List.of(),
                    Set.of("voiceTakeId", "audioSha256", "cueFrames", "previousVideoSha256", "previousRenderId")),
            new PreviewContract("EP007-SHOT03-PUBLIC-KEY-V1-VISUAL",
                    "EP007 exact approved input required.",
                    Map.of(),
                    List.of(),
                    Set.of("voiceTakeId", "audioSha256", "cueFrames", "previousVideoSha256", "previousRenderId")),
            new PreviewContract("EP007-SHOT04-RSA-MATH-V1-VISUAL",
                    "EP007 exact approved input required.",
                    Map.of(),
                    List.of(),
                    Set.of("voiceTakeId", "audioSha256", "cueFrames", "previousVideoSha256", "previousRenderId")),
            new PreviewContract("EP007-SHOT05-RSA-SCALE-V1-VISUAL",
                    "EP007 exact approved input required.",
                    Map.of(),
                    List.of(),
                    Set.of("voiceTakeId", "audioSha256", "cueFrames", "previousVideoSha256", "previousRenderId")),
            new PreviewContract("EP007-SHOT06-AUTHENTICATION-V1-VISUAL",
                    "EP007 exact approved input required.",
                    Map.of(),
                    List.of(),
                    Set.of("voiceTakeId", "audioSha256", "cueFrames", "previousVideoSha256", "previousRenderId"))
    ).collect(Collectors.toUnmodifiableMap(PreviewContract::composition, Function.identity()));

    void require(Map<String, Object> props) {
        boolean approved = Boolean.TRUE.equals(props.get("directorCpuApproved"))
                && Boolean.FALSE.equals(props.get("previewOnly"));
        boolean exact = pinned.entrySet().stream().allMatch(pin -> pin.getValue().equals(props.get(pin.getKey())));
        boolean shaped = shapes.stream().allMatch(shape ->
                shape.pattern().matcher(String.valueOf(props.get(shape.property()))).matches());
        if (!approved || !exact || !shaped || !props.keySet().containsAll(required))
            throw new ResponseStatusException(HttpStatus.CONFLICT, refusal);
    }

    /** SHOTs that continue the world of a locked predecessor also carry its original properties. */
    private static Set<String> chained(String predecessorProps) {
        Set<String> required = new HashSet<>(Set.of(
                "voiceTakeId", "voiceAudioSha256", "voiceAudioBytes", "verifiedCues", "eventFrames", "visualBeats",
                "previousVideoSha256", "previousWorldStartFrame", "breathFrames", "renderRequestId"));
        required.add(predecessorProps);
        return Set.copyOf(required);
    }
}
