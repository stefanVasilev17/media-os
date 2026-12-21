package com.architecturalthinking.mediaos.workflow;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Maps validated, immutable source data to ordinary review drafts, not native approvals. */
final class FactoryPackageDrafts {
    private FactoryPackageDrafts() {}

    static Map<String,Object> build(EpisodePackageValidator.Validated source, UUID packageId, String stage) {
        var result = new LinkedHashMap<String,Object>();
        result.put("overview", source.title());
        result.put("sourcePackageId", packageId.toString());
        result.put("sourcePackageSha256", source.sha256());
        result.put("sourceVisualIdentity", source.document().path("visualIdentity"));
        int start = 0;
        List<Map<String,Object>> shots = new ArrayList<>();
        for (var shot : source.document().path("shots")) {
            int end = start + shot.path("editorialDurationSeconds").asInt();
            if ("SCRIPT".equals(stage)) {
                shots.add(Map.of("shotKey",shot.path("shotKey").asText(), "title",shot.path("title").asText(),
                        "narration",shot.path("narration").asText(), "voiceDirection",shot.path("voiceDirection").asText(),
                        "startSecond",start,"endSecond",end));
            } else if ("SCENE".equals(stage)) {
                shots.add(Map.of("shotKey",shot.path("shotKey").asText(),"title",shot.path("title").asText(),
                        "visualGoal",shot.path("visualGoal").asText(),"visualPlanMarkdown",
                        "Approved episode visual identity:\n" + source.document().path("visualIdentity") + "\nOriginal shot source:\n" + shot));
            } else throw new IllegalArgumentException("Only SCRIPT or SCENE package drafts are supported.");
            start = end;
        }
        result.put("SCRIPT".equals(stage) ? "timeline" : "shots", shots);
        if ("SCRIPT".equals(stage)) result.put("targetDurationSeconds", source.document().path("episode").path("targetDurationSeconds").asInt());
        return result;
    }
}
