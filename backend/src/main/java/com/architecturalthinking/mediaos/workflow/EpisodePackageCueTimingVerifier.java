package com.architecturalthinking.mediaos.workflow;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class EpisodePackageCueTimingVerifier {
    private static final double AUDIO_DURATION_TOLERANCE_SECONDS = 0.75;
    private static final Pattern NONVERBAL_PAUSE_TAG = Pattern.compile("(?i)\\[(?:long\\s+)?pause\\]");
    private final ObjectMapper mapper;

    public EpisodePackageCueTimingVerifier(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public record CueTime(String beatId, String cueAnchor, double startSeconds, double endSeconds) {}
    public record Result(boolean verified, String failureCode, List<CueTime> cues) {
        static Result fail(String code) { return new Result(false, code, List.of()); }
        static Result pass(List<CueTime> cues) { return new Result(true, "VERIFIED", List.copyOf(cues)); }
    }

    public Result verify(String narration, String visualStoryJson,
                         String providerAlignmentJson, BigDecimal measuredDuration) {
        if (measuredDuration == null || measuredDuration.signum() <= 0)
            return Result.fail("MEASURED_AUDIO_DURATION_MISSING");

        JsonNode story;
        JsonNode provider;
        try {
            story = mapper.readTree(visualStoryJson);
            provider = mapper.readTree(providerAlignmentJson);
        } catch (Exception ex) {
            return Result.fail("STORY_OR_PROVIDER_TIMING_MALFORMED");
        }
        JsonNode beats = story.path("visualBeats");
        if (!beats.isArray() || beats.isEmpty())
            return Result.fail("VISUAL_BEATS_MISSING");
        String spokenNarration = normalize(narration);
        if (spokenNarration.isBlank())
            return Result.fail("WORKING_NARRATION_MISSING");

        boolean slowNatural = SlowNaturalVoicePrompt.DELIVERY_MODE.equals(
                provider.path("mediaos_delivery_mode").asText(""));
        if (slowNatural && !EpisodePackageValidator.sha256(narration).equalsIgnoreCase(
                provider.path("mediaos_spoken_script_sha256").asText("")))
            return Result.fail("SPOKEN_AUDIO_DIFFERS_FROM_CURRENT_NARRATION");

        Result last = Result.fail("PROVIDER_ALIGNMENT_MISSING_OR_INVALID");
        for (String key : List.of("alignment", "normalized_alignment")) {
            Timeline timeline = parseTimeline(provider.path(key),
                    measuredDuration.doubleValue(), slowNatural);
            if (timeline == null) continue;
            last = compare(timeline, spokenNarration, beats);
            if (last.verified()) return last;
        }
        return last;
    }

    /** Convert the existing verified provider result into the generic factory clock.
     * Owner, selected audio bytes and predecessor admission remain the caller's responsibility. */
    public com.architecturalthinking.mediaos.control.PackageFirstPassTiming.Timeline firstPassTimeline(
            String narration,String visualStoryJson,String providerAlignmentJson,
            BigDecimal measuredDuration,int audioOffsetFrames) {
        var result=verify(narration,visualStoryJson,providerAlignmentJson,measuredDuration);
        if(!result.verified())throw new IllegalArgumentException(result.failureCode());
        var source=result.cues().stream().map(c->new com.architecturalthinking.mediaos.control.PackageFirstPassTiming.Anchor(
                c.beatId(),c.cueAnchor())).toList();
        var aligned=result.cues().stream().map(c->new com.architecturalthinking.mediaos.control.PackageFirstPassTiming.AlignedCue(
                c.beatId(),c.cueAnchor(),BigDecimal.valueOf(c.startSeconds()),BigDecimal.valueOf(c.endSeconds()))).toList();
        return com.architecturalthinking.mediaos.control.PackageFirstPassTiming.compile(measuredDuration,audioOffsetFrames,source,aligned);
    }

    public java.util.OptionalDouble firstSpokenTermStartSeconds(
            String narration,String providerAlignmentJson,
            BigDecimal measuredDuration,String term) {
        if(narration==null||providerAlignmentJson==null
                ||measuredDuration==null||measuredDuration.signum()<=0)
            return java.util.OptionalDouble.empty();
        String spoken=normalize(narration);
        String keyword=normalize(term);
        if(spoken.isBlank()||keyword.isBlank()||keyword.contains(" "))
            return java.util.OptionalDouble.empty();
        Matcher occurrence=Pattern.compile("(?<![a-z0-9])"
                +Pattern.quote(keyword)+"(?![a-z0-9])").matcher(spoken);
        if(!occurrence.find())return java.util.OptionalDouble.empty();
        JsonNode provider;
        try {provider=mapper.readTree(providerAlignmentJson);}
        catch(Exception malformed){return java.util.OptionalDouble.empty();}
        boolean slowNatural=SlowNaturalVoicePrompt.DELIVERY_MODE.equals(
                provider.path("mediaos_delivery_mode").asText(""));
        if(slowNatural&&!EpisodePackageValidator.sha256(narration).equalsIgnoreCase(
                provider.path("mediaos_spoken_script_sha256").asText("")))
            return java.util.OptionalDouble.empty();
        for(String key:List.of("alignment","normalized_alignment")){
            Timeline timeline=parseTimeline(provider.path(key),
                    measuredDuration.doubleValue(),slowNatural);
            if(timeline==null)continue;
            int narrationAt=timeline.text().indexOf(spoken);
            if(narrationAt<0)continue;
            int termAt=narrationAt+occurrence.start();
            if(termAt<0||termAt>=timeline.indices().size())continue;
            double time=timeline.starts().get(timeline.indices().get(termAt));
            if(Double.isFinite(time)&&time>=0&&time<=measuredDuration.doubleValue())
                return java.util.OptionalDouble.of(round(time));
        }
        return java.util.OptionalDouble.empty();
    }

    public record TimedWord(String text, double startSeconds, double endSeconds) {}

    /** Use the exact saved narration and provider character alignment, never estimated timings. */
    public List<TimedWord> subtitleWords(String narration, String alignmentJson, BigDecimal duration) {
        if (narration == null || narration.isBlank() || duration == null || duration.signum() <= 0)
            throw new IllegalArgumentException("Saved narration or audio duration missing");
        final JsonNode provider;
        try { provider = mapper.readTree(alignmentJson); }
        catch (Exception malformed) { throw new IllegalArgumentException("Saved alignment missing or malformed"); }
        if (provider == null || !provider.isObject())
            throw new IllegalArgumentException("Saved alignment missing");
        boolean slow = SlowNaturalVoicePrompt.DELIVERY_MODE.equals(provider.path("mediaos_delivery_mode").asText(""));
        if (slow && !EpisodePackageValidator.sha256(narration).equalsIgnoreCase(
                provider.path("mediaos_spoken_script_sha256").asText("")))
            throw new IllegalArgumentException("Saved alignment belongs to a different narration");
        String spoken = normalize(narration);
        for (String key : List.of("alignment", "normalized_alignment")) {
            Timeline timeline = parseTimeline(provider.path(key), duration.doubleValue(), slow);
            if (timeline == null) continue;
            int at = timeline.text().indexOf(spoken);
            if (at < 0 || spoken.isBlank()) continue;
            List<TimedWord> words = new ArrayList<>();
            int cursor = 0;
            boolean valid = true;
            String leading = "";
            for (String word : narration.strip().split("\\s+")) {
                String token = normalize(word);
                if (token.isBlank()) {
                    if (words.isEmpty()) leading += word + " ";
                    else {
                        TimedWord previous = words.remove(words.size()-1);
                        words.add(new TimedWord(previous.text()+" "+word, previous.startSeconds(), previous.endSeconds()));
                    }
                    continue;
                }
                int begin = spoken.indexOf(token, cursor);
                if (begin < 0 || !spoken.substring(cursor,begin).isBlank()) { valid=false; break; }
                int end = begin + token.length();
                double start = timeline.starts().get(timeline.indices().get(at+begin));
                double finish = timeline.ends().get(timeline.indices().get(at+end-1));
                if (finish < start || finish > duration.doubleValue() + 0.001) { valid=false; break; }
                words.add(new TimedWord(leading+word,start,finish));
                leading = "";
                cursor = end;
            }
            if (valid && cursor == spoken.length() && !words.isEmpty()) return List.copyOf(words);
        }
        throw new IllegalArgumentException("No valid character alignment matches the complete locked narration");
    }

    private Result compare(Timeline timeline, String narration, JsonNode beats) {
        int narrationStart = timeline.text().indexOf(narration);
        if (narrationStart < 0)
            return Result.fail("SPOKEN_AUDIO_DIFFERS_FROM_CURRENT_NARRATION");
        int cursor = narrationStart;
        int narrationEnd = narrationStart + narration.length();
        List<CueTime> out = new ArrayList<>();
        for (JsonNode beat : beats) {
            String id = beat.path("beatId").asText("");
            String source = beat.path("cueAnchor").asText("");
            String anchor = normalize(source);
            if (id.isBlank() || anchor.isBlank() || !narration.contains(anchor))
                return Result.fail("VISUAL_CUE_NOT_IN_CURRENT_NARRATION");
            int begin = timeline.text().indexOf(anchor, cursor);
            if (begin < 0 || begin + anchor.length() > narrationEnd)
                return Result.fail("VISUAL_CUE_NOT_ALIGNED_IN_AUDIO_ORDER");
            int startCharacter = timeline.indices().get(begin);
            int endCharacter = timeline.indices().get(begin + anchor.length() - 1);
            double start = timeline.starts().get(startCharacter);
            double end = timeline.ends().get(endCharacter);
            if (!Double.isFinite(start) || !Double.isFinite(end) || end < start)
                return Result.fail("INVALID_CUE_TIME_BOUNDS");
            out.add(new CueTime(id, source, round(start), round(end)));
            cursor = begin + anchor.length();
        }
        return Result.pass(out);
    }

    private Timeline parseTimeline(JsonNode payload, double duration,
                                   boolean stripNonverbalPauseTags) {
        if (!payload.isObject()) return null;
        JsonNode letters = payload.path("characters");
        JsonNode startTimes = payload.path("character_start_times_seconds");
        JsonNode endTimes = payload.path("character_end_times_seconds");
        if (!letters.isArray() || letters.isEmpty() || !startTimes.isArray()
                || !endTimes.isArray() || letters.size() != startTimes.size()
                || letters.size() != endTimes.size() || letters.size() > 30000) return null;
        List<Double> starts = new ArrayList<>();
        List<Double> ends = new ArrayList<>();
        StringBuilder rawText = new StringBuilder();
        List<Integer> rawOffsets = new ArrayList<>();
        double previousStart = 0;
        for (int i = 0; i < letters.size(); i++) {
            JsonNode letter = letters.get(i);
            JsonNode start = startTimes.get(i);
            JsonNode end = endTimes.get(i);
            if (!letter.isTextual() || !start.isNumber() || !end.isNumber()) return null;
            double from = start.doubleValue();
            double to = end.doubleValue();
            if (!Double.isFinite(from) || !Double.isFinite(to) || from < 0
                    || to < from || to > duration + AUDIO_DURATION_TOLERANCE_SECONDS
                    || from + 0.0001 < previousStart) return null;
            starts.add(from);
            ends.add(to);
            previousStart = from;
            String raw = letter.asText();
            rawText.append(raw);
            for (int p = 0; p < raw.length(); p++) rawOffsets.add(i);
            if (rawText.length() > 60000) return null;
        }

        boolean[] skipped = new boolean[rawText.length()];
        if (stripNonverbalPauseTags) {
            Matcher markers = NONVERBAL_PAUSE_TAG.matcher(rawText);
            while (markers.find())
                for (int p = markers.start(); p < markers.end(); p++) skipped[p] = true;
        }

        StringBuilder normalized = new StringBuilder();
        List<Integer> offsets = new ArrayList<>();
        for (int p = 0; p < rawText.length();) {
            int cp = Character.codePointAt(rawText, p);
            int width = Character.charCount(cp);
            if (!skipped[p]) {
                if (Character.isLetterOrDigit(cp)) {
                    String lower = new String(Character.toChars(cp)).toLowerCase(Locale.ROOT);
                    normalized.append(lower);
                    for (int j = 0; j < lower.length(); j++) offsets.add(rawOffsets.get(p));
                } else if (Character.isWhitespace(cp) && normalized.length() > 0
                        && normalized.charAt(normalized.length()-1) != ' ') {
                    normalized.append(' ');
                    offsets.add(rawOffsets.get(p));
                }
            }
            p += width;
        }
        return new Timeline(normalized.toString().trim(), offsets, starts, ends);
    }

    static String normalize(String source) {
        if (source == null) return "";
        StringBuilder result = new StringBuilder();
        source.codePoints().forEach(cp -> {
            if (Character.isLetterOrDigit(cp)) {
                result.append(new String(Character.toChars(cp)).toLowerCase(Locale.ROOT));
            } else if (Character.isWhitespace(cp) && result.length() > 0
                    && result.charAt(result.length()-1) != ' ') {
                result.append(' ');
            }
        });
        return result.toString().trim();
    }

    private static double round(double value) {
        return Math.round(value * 1000.0) / 1000.0;
    }

    private record Timeline(String text, List<Integer> indices,
                            List<Double> starts, List<Double> ends) {}
}
