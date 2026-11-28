package com.architecturalthinking.mediaos.workflow;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Editorial suggestions, never approvals, only for the eight reviewed EP004 extracts. */
final class Ep004ShortPublishingDrafts {
    private static final String PACKAGE="d11d02a2-b649-44c9-a022-4405149f675e";
    private static final String MASTER="d93801a75e6cd3d691c3e764cb8874e66bb8ef8d4acf178d8e16e920304dfd9c";
    private static final Set<String> REELS=Set.of(
        "bc2e5257-d879-469d-9546-a9402daf4242","d4bb4e77-3739-43d7-b1bb-4a8a4ba0bb0f",
        "84464ffb-c611-469f-922d-40edde3e54b8","3c56ad5b-d8d8-4d2f-a98f-71c625b258c7",
        "5e3bdf3d-80df-4ee3-8b80-e481894b4937","4b055481-94cc-485e-a971-62ccee8d4bae",
        "507f8469-0d2d-42fb-9c65-f6d11337cd57","c400cc12-3d6e-4ff0-a1d9-32429e273957");
    private static EpisodeReelService.ShortMetadata draft(int priority,int day,String title,String description,String tags){
        return new EpisodeReelService.ShortMetadata(0,title,description+"\n\nExplore the full Microsoft 365 incident breakdown on Architectural Thinking.",tags,priority,day,false);
    }
    private static final Map<String,EpisodeReelService.ShortMetadata> DRAFTS=Map.of(
        "When Failover Spreads the Failure",draft(1,0,"Why Failover Can Make an Outage Worse",
            "Automatic failover redirects work to surviving servers. If they cannot safely absorb that work, a local failure can become a cascading outage. The key is usable capacity, not just another healthy destination.",
            "#DistributedSystems #SystemDesign #SRE #Microsoft365"),
        "Restarting a Server Is Not Recovery",draft(2,1,"Why Restarting a Server Is Not Recovery",
            "A server can restart successfully while the conditions that caused its failure remain. Stable recovery requires controlling the workload and removing the failure trigger, not simply bringing processes back online.",
            "#SiteReliabilityEngineering #DistributedSystems #CloudInfrastructure"),
        "When Faster Hardware Reveals Hidden Concurrency Bugs",draft(3,3,"How Faster Hardware Can Expose a Hidden Concurrency Bug",
            "A software defect may stay hidden in testing and emerge under different production hardware and concurrency conditions. More compute does not guarantee safer execution when threads compete for shared resources.",
            "#Concurrency #SoftwareArchitecture #ReliabilityEngineering"),
        "Healthy Does Not Mean Ready",draft(4,5,"Why Healthy Servers Can Still Be Unsafe for Traffic",
            "A passing health check tells us something about a server, but not necessarily whether it can absorb additional production traffic. Readiness decisions must account for the work a destination can safely handle.",
            "#HealthChecks #SystemDesign #SRE"),
        "How Missing Capacity Amplifies Failure",draft(5,7,"How Lost Server Capacity Can Amplify an Outage",
            "When infrastructure is removed from service, the same workload may place more pressure on the remaining servers. Learn why capacity headroom matters during maintenance and failure.",
            "#CapacityPlanning #CloudInfrastructure #DistributedSystems"),
        "The Hidden Assumption Behind Failover",draft(6,9,"The Hidden Assumption Behind Automatic Failover",
            "Failover assumes another destination can safely take the work. Redundancy alone is not enough when the remaining infrastructure is already under pressure or shares a failure condition.",
            "#Failover #HighAvailability #SoftwareArchitecture"),
        "Why Traffic Volume Can Be Misleading",draft(7,11,"Why Total Traffic Can Hide a Capacity Problem",
            "Traffic volume is only part of the reliability picture. Where requests land and how much work each remaining server can safely handle can matter more than the aggregate arrival rate.",
            "#LoadBalancing #CapacityPlanning #DistributedSystems"),
        "Local Success, Global Failure",draft(8,13,"How Correct Local Decisions Can Cause Global Failure",
            "A routing decision can be correct for one component while increasing the pressure on the wider system. Resilience requires reasoning about the combined effects of local decisions.",
            "#SoftwareArchitecture #DistributedSystems #SystemDesign")
    );
    static EpisodeReelService.ShortMetadata forSource(UUID packageId,String masterSha,UUID reelId,String title){
        if(PACKAGE.equals(packageId.toString())&&MASTER.equals(masterSha)&&REELS.contains(reelId.toString())&&DRAFTS.containsKey(title))
            return DRAFTS.get(title);
        String safe=title.codePointCount(0,title.length())>100?title.substring(0,title.offsetByCodePoints(0,100)):title;
        return new EpisodeReelService.ShortMetadata(0,safe,"","",null,null,false);
    }
    private Ep004ShortPublishingDrafts(){}
}
