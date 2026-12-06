package com.architecturalthinking.mediaos.concept;

import java.util.*;

/** Deterministic offline v2 validation. No dispatch, identity attestation or approval. */
public final class FeedbackAwareContract {
    private FeedbackAwareContract() {}
    public static final Set<String> EDITABLE=Set.of("hook","centralQuestion","viewerPromise","architecturalConflict",
        "humanBusinessConsequence","storyOutline","normalPath","failurePath","ahaMoments","shorts",
        "architectureNodes","effort","risks","thumbnailConcept");
    public record Binding(UUID packetId,String packetSha256,UUID sourceBatch,int sourceRevision,UUID targetRun,
                          UUID revisionRequest,UUID qaRequest,String inputSha256) {}
    public record Directive(UUID feedbackId,String path,boolean editable) {}
    public record Journal(UUID feedbackId,String path,String disposition,String reason,String learningCandidate) {}
    public record Revision(Binding binding,List<String> changedPaths,List<Journal> journal) {}
    public record Review(UUID feedbackId,String path,String status,String evidence,String nextAction) {}
    public record Regression(String path,String severity,String evidence) {}
    public record Learning(UUID feedbackId,String candidate,String recommendation,String reason,String regressionCheck) {}
    public record Qa(Binding binding,String revisionSha256,List<Review> reviews,List<UUID> unresolvedFeedbackIds,
                     List<Regression> regressions,List<Learning> learningReviews,String recommendation,String globalLearningStatus) {}
    public record Verdict(int feedbackCount,int changedFieldCount,int unresolvedCount,int regressionCount,
                          String recommendation,boolean advisoryOnly,boolean deliveryVerified) {}

    public static Directive directive(UUID id,String key,String field){
        require(id!=null&&key!=null&&key.matches("[ABC]")&&field!=null&&field.matches("[A-Za-z][A-Za-z0-9_]*"));
        return new Directive(id,"payload.concepts["+(key.charAt(0)-'A')+"]."+field,EDITABLE.contains(field));
    }
    public static void validateBinding(Binding b){
        require(b!=null&&b.packetId()!=null&&b.sourceBatch()!=null&&b.targetRun()!=null&&b.revisionRequest()!=null&&b.qaRequest()!=null);
        require(b.sourceRevision()>=1&&b.sourceRevision()<=20&&hash(b.packetSha256())&&hash(b.inputSha256()));
        require(new HashSet<>(List.of(b.packetId(),b.sourceBatch(),b.targetRun(),b.revisionRequest(),b.qaRequest())).size()==5);
    }
    public static Verdict validate(Binding expected,List<Directive> directives,Map<String,String> before,Map<String,String> after,
                                   Revision revision,String actualRevisionHash,Qa qa){
        validateBinding(expected);
        require(revision!=null&&qa!=null&&expected.equals(revision.binding())&&expected.equals(qa.binding()));
        require(hash(actualRevisionHash)&&actualRevisionHash.equals(qa.revisionSha256()));
        require(directives!=null&&!directives.isEmpty()&&directives.size()<=10&&before!=null&&after!=null&&!before.isEmpty()&&before.keySet().equals(after.keySet()));
        require(before.values().stream().allMatch(FeedbackAwareContract::hash)&&after.values().stream().allMatch(FeedbackAwareContract::hash));
        Map<UUID,Directive> targets=new HashMap<>();Set<String> allowed=new HashSet<>();
        for(var d:directives){
            require(d!=null&&d.feedbackId()!=null&&before.containsKey(d.path())&&d.path().matches("payload\\.concepts\\[[0-2]\\]\\.[A-Za-z][A-Za-z0-9_]*"));
            require(d.editable()==EDITABLE.contains(d.path().substring(d.path().lastIndexOf('.')+1))&&targets.putIfAbsent(d.feedbackId(),d)==null);
            if(d.editable())allowed.add(d.path());
        }
        Set<String> changed=new HashSet<>();before.forEach((p,h)->{if(!h.equals(after.get(p)))changed.add(p);});
        require(allowed.containsAll(changed)&&unique(revision.changedPaths()).equals(changed));
        require(revision.journal()!=null&&revision.journal().size()==targets.size());
        Map<UUID,Journal> journal=new HashMap<>();Map<UUID,String> candidates=new HashMap<>();
        for(var j:revision.journal()){
            require(j!=null&&targets.containsKey(j.feedbackId())&&journal.putIfAbsent(j.feedbackId(),j)==null);
            var d=targets.get(j.feedbackId());require(d.path().equals(j.path())&&text(j.reason()));
            require(j.disposition()!=null&&Set.of("CHANGED","RETAINED","DEFERRED").contains(j.disposition()));
            require("CHANGED".equals(j.disposition())==changed.contains(d.path())&&(d.editable()||"DEFERRED".equals(j.disposition())));
            if(j.learningCandidate()!=null){require(text(j.learningCandidate()));candidates.put(j.feedbackId(),j.learningCandidate());}
        }
        require(qa.reviews()!=null&&qa.reviews().size()==targets.size());Set<UUID> seen=new HashSet<>(),unresolved=new HashSet<>();
        for(var r:qa.reviews()){
            require(r!=null&&targets.containsKey(r.feedbackId())&&seen.add(r.feedbackId())&&targets.get(r.feedbackId()).path().equals(r.path()));
            require(r.status()!=null&&Set.of("RESOLVED","PARTIAL","UNRESOLVED","DEFERRED").contains(r.status())&&text(r.evidence())&&text(r.nextAction()));
            require(!"RESOLVED".equals(r.status())||changed.contains(r.path()));
            require(targets.get(r.feedbackId()).editable()||"DEFERRED".equals(r.status()));
            if(!"RESOLVED".equals(r.status()))unresolved.add(r.feedbackId());
        }
        require(unique(qa.unresolvedFeedbackIds()).equals(unresolved));
        require(qa.regressions()!=null&&qa.regressions().size()<=100);Set<String> regressionPaths=new HashSet<>();
        for(var r:qa.regressions())require(r!=null&&before.containsKey(r.path())&&regressionPaths.add(r.path())&&r.severity()!=null&&Set.of("BLOCKER","MAJOR","MINOR").contains(r.severity())&&text(r.evidence()));
        require(qa.learningReviews()!=null&&qa.learningReviews().size()==candidates.size());seen.clear();
        for(var l:qa.learningReviews())require(l!=null&&candidates.containsKey(l.feedbackId())&&seen.add(l.feedbackId())&&candidates.get(l.feedbackId()).equals(l.candidate())&&l.recommendation()!=null&&Set.of("ACCEPT_CANDIDATE","REFINE","REJECT").contains(l.recommendation())&&text(l.reason())&&text(l.regressionCheck()));
        require("NOT_APPROVED".equals(qa.globalLearningStatus())&&qa.recommendation()!=null&&Set.of("PASS_ADVISORY","REVISION_REQUIRED","BLOCKED").contains(qa.recommendation()));
        require(!"PASS_ADVISORY".equals(qa.recommendation())||(unresolved.isEmpty()&&qa.regressions().isEmpty()));
        return new Verdict(targets.size(),changed.size(),unresolved.size(),qa.regressions().size(),qa.recommendation(),true,false);
    }
    private static <T> Set<T> unique(List<T> list){require(list!=null&&list.stream().noneMatch(Objects::isNull));var set=new HashSet<>(list);require(set.size()==list.size());return set;}
    private static boolean text(String s){return s!=null&&!s.isBlank()&&s.length()<=4000;}
    private static boolean hash(String s){return s!=null&&s.matches("[a-f0-9]{64}");}
    private static void require(boolean valid){if(!valid)throw new IllegalArgumentException("Feedback-aware contract mismatch");}
}
