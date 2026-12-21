package com.architecturalthinking.mediaos.workflow;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.regex.Pattern;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;

/** Compiles an explicitly approved, declarative native scene; never executes generated code. */
public final class FactoryShotSceneCompiler {
    public static final String COMPOSITION = "AT-FACTORY-REVISION-SHOT";
    public static final String ENGINE = "AT_FACTORY_REVISION_SHOT_V1";
    static final Set<String> PREMIUM_SHAPES = Set.of(
            "enterprise-server@4", "network-gateway@4", "traffic-router@4", "database@1", "memory-cache@1", "message-broker@1", "object-storage@1", "dns-resolver@1", "network-firewall@1", "rate-limiter@1", "circuit-breaker@1", "scheduler@1", "identity-provider@1", "credential-vault@1", "payment-terminal@1", "payment-card@1", "bank-issuer@1", "transaction-ledger@1", "risk-engine@1", "monitoring-dashboard@1", "container-orchestrator@1");
    static final Set<String> STATES = Set.of("quiet", "active", "success", "waiting", "failure");
    public static final String FORMAT_INSTRUCTIONS = """
            To hand off renderable visual direction, include exactly one fenced native-scene block.
            Its body is JSON: {"beats":[{"anchor":"exact unique spoken words from the narration",
            "objects":[{"shape":"box","x":0,"y":0,"z":0,"color":"#38bdf8"}]}]}.
            Supply 1–24 beats in spoken order, with 1–12 objects per beat. Allowed shapes: box,
            cylinder, sphere. Coordinates must be in [-5,5] and colors must be six-digit hex.
            For actual premium objects, prefer a versioned library ID in shape instead of a primitive:
            enterprise-server@4, network-gateway@4, traffic-router@4, database@1, memory-cache@1, message-broker@1, object-storage@1, dns-resolver@1, network-firewall@1, rate-limiter@1, circuit-breaker@1, scheduler@1, identity-provider@1, credential-vault@1, payment-terminal@1, payment-card@1, bank-issuer@1, transaction-ledger@1, risk-engine@1, monitoring-dashboard@1, container-orchestrator@1.
            Premium objects require the same x,y,z,color fields and may add state (quiet,active,success,waiting,failure),
            scale (0.25–0.9), yaw (-3.14159–3.14159 radians). color is validated but premium materials use the shared asset palette.
            Each beat may optionally specify cameraZoom (1–1.08); the renderer smoothly reframes within the bounded world.
            Use genuine teaching states only; do not imply successful verification before it occurs. Assets are review candidates.
            Preserve the approved Visual Plan's intent; make each beat describe its planned objects.
            """;
    private static final Pattern BLOCK = Pattern.compile("(?m)^```native-scene[ \\t]*\\R([\\s\\S]*?)^```[ \\t]*$");

    private FactoryShotSceneCompiler() {}

    public record NativeObject(String shape, double x, double y, double z, String color,
                               String state, Double scale, Double yaw) {}
    public record NativeBeat(String anchor, List<NativeObject> objects, Double cameraZoom) {}
    public record Compiled(int durationInFrames, List<NativeBeat> nativeBeats,
                           List<Map<String, Object>> verifiedCues) {}

    public static Compiled compile(ObjectMapper mapper, String visualDirection, byte[] audio, String alignment) {
        var beats = nativeBeats(mapper, visualDirection);
        var seconds = pcmDuration(audio);
        try {
            var cues = Ep002VoiceBeatResolver.resolve(mapper, alignment, seconds,
                    beats.stream().map(NativeBeat::anchor).toList(), beats.size());
            List<Map<String, Object>> verified = new ArrayList<>();
            for (var cue : cues) verified.add(Map.of("beatId", "beat-" + cue.beatNumber(),
                    "anchor", cue.spokenAnchor(), "startFrame", cue.startFrame(), "endFrame", cue.endFrame()));
            return new Compiled(cues.getLast().endFrame(), beats, List.copyOf(verified));
        } catch (IllegalArgumentException error) {
            throw conflict(error.getMessage());
        }
    }

    static List<NativeBeat> nativeBeats(ObjectMapper mapper, String direction) {
        var blocks = BLOCK.matcher(direction == null ? "" : direction);
        if (!blocks.find()) throw conflict("The approved visual direction needs one fenced native-scene block.");
        String json = blocks.group(1);
        if (blocks.find()) throw conflict("Only one native-scene block is permitted.");
        try {
            var root = mapper.reader().with(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                    .with(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY).readTree(json);
            var beats = root.path("beats");
            if (!root.isObject() || root.size() != 1 || !beats.isArray() || beats.isEmpty() || beats.size() > 24)
                throw conflict("A native scene requires 1–24 authored beats.");
            List<NativeBeat> result = new ArrayList<>();
            for (var beat : beats) {
                String anchor = text(beat.path("anchor")).trim();
                var objects = beat.path("objects");
                if (!beat.isObject() || !allowedFields(beat, Set.of("anchor", "objects", "cameraZoom")) || anchor.isEmpty() || anchor.length() > 200
                        || !objects.isArray() || objects.isEmpty() || objects.size() > 12)
                    throw conflict("Each native beat requires an exact spoken anchor and 1–12 objects.");
                List<NativeObject> geometry = new ArrayList<>();
                for (var object : objects) {
                    String shape = text(object.path("shape"));
                    String color = text(object.path("color"));
                    boolean premium = PREMIUM_SHAPES.contains(shape);
                    if (!object.isObject() || !allowedFields(object, premium
                            ? Set.of("shape", "x", "y", "z", "color", "state", "scale", "yaw")
                            : Set.of("shape", "x", "y", "z", "color"))
                            || (!premium && !List.of("box", "cylinder", "sphere").contains(shape))
                            || !color.matches("#[0-9A-Fa-f]{6}"))
                        throw conflict("Unsupported native-scene geometry or color.");
                    String state = object.has("state") ? text(object.path("state")) : null;
                    if (state != null && !STATES.contains(state)) throw conflict("Unsupported premium asset state.");
                    geometry.add(new NativeObject(shape, coordinate(object.path("x")),
                            coordinate(object.path("y")), coordinate(object.path("z")), color, state,
                            optionalNumber(object, "scale", .25, .9), optionalNumber(object, "yaw", -Math.PI, Math.PI)));
                }
                result.add(new NativeBeat(anchor, List.copyOf(geometry), optionalNumber(beat, "cameraZoom", 1, 1.08)));
            }
            return List.copyOf(result);
        } catch (com.fasterxml.jackson.core.JsonProcessingException error) {
            throw conflict("The native-scene block must be valid JSON.");
        }
    }

    private static boolean allowedFields(JsonNode node, Set<String> allowed) {
        var names = node.fieldNames();
        while (names.hasNext()) if (!allowed.contains(names.next())) return false;
        return true;
    }

    private static Double optionalNumber(JsonNode node, String key, double min, double max) {
        if (!node.has(key)) return null;
        JsonNode value = node.get(key);
        double number = value.asDouble();
        if (!value.isNumber() || !Double.isFinite(number) || number < min || number > max)
            throw conflict("Invalid native scene parameter: " + key);
        return number;
    }

    private static String text(JsonNode node) { return node.isTextual() ? node.textValue() : ""; }

    private static double coordinate(JsonNode value) {
        double n = value.doubleValue();
        if (!value.isNumber() || !Double.isFinite(n) || Math.abs(n) > 5)
            throw conflict("Native object coordinates must be numbers in [-5,5].");
        return n;
    }

    static BigDecimal pcmDuration(byte[] bytes) {
        if (bytes == null || bytes.length < 44 || bytes.length > 24 * 1024 * 1024
                || bytes[0] != 'R' || bytes[1] != 'I' || bytes[2] != 'F' || bytes[3] != 'F'
                || bytes[8] != 'W' || bytes[9] != 'A' || bytes[10] != 'V' || bytes[11] != 'E')
            throw conflict("An approved uncompressed PCM WAV take is required.");
        try (var in = AudioSystem.getAudioInputStream(new ByteArrayInputStream(bytes))) {
            var format = in.getFormat();
            if ((!AudioFormat.Encoding.PCM_SIGNED.equals(format.getEncoding())
                    && !AudioFormat.Encoding.PCM_UNSIGNED.equals(format.getEncoding()))
                    || format.isBigEndian() || format.getFrameSize() <= 0
                    || format.getSampleRate() < 8000 || format.getSampleRate() > 192000
                    || in.getFrameLength() <= 0 || in.getFrameLength() > bytes.length / format.getFrameSize()
                    || in.readAllBytes().length != in.getFrameLength() * format.getFrameSize())
                throw conflict("The selected take is not a complete, supported PCM WAV.");
            return BigDecimal.valueOf(in.getFrameLength()).divide(
                    BigDecimal.valueOf(format.getSampleRate()), 12, RoundingMode.HALF_UP);
        } catch (java.io.IOException | javax.sound.sampled.UnsupportedAudioFileException error) {
            throw conflict("The selected take is not a readable PCM WAV.");
        }
    }

    public static String sha256(byte[] value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value)); }
        catch (NoSuchAlgorithmException failure) { throw new IllegalStateException(failure); }
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
