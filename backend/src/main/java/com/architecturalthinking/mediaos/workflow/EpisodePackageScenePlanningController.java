package com.architecturalthinking.mediaos.workflow;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/episode-packages")
public class EpisodePackageScenePlanningController {
    private final EpisodePackageScenePlanningService planning;
    public EpisodePackageScenePlanningController(EpisodePackageScenePlanningService planning) { this.planning=planning; }
    @GetMapping("/{packageId}/shots/{shotKey}/scene-plan")
    public ResponseEntity<EpisodePackageScenePlanningService.Preview> preview(@PathVariable UUID packageId,
                                                                              @PathVariable String shotKey) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(planning.preview(packageId,shotKey));
    }
}
