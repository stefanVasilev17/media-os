package com.architecturalthinking.mediaos.concept;

import java.util.*;

/** Policy v1.1 decision rules; inputs are server-derived findings, never agent authority. */
public final class DirectorAcceptanceContract {
    private DirectorAcceptanceContract() {}
    public static final String POLICY="mediaos.director-acceptance.v1.1";
    private static final Set<String> EDITORIAL_FIELDS=Set.of("hook","viewerPromise","thumbnailConcept","effort");
    public record Finding(String id,String path,String severity,String status,String evidenceSha256) {}
    public record Risk(String findingId,String path,String severity,String category,String evidenceSha256,
                       String justification,boolean editorialOnlyConfirmed,boolean majorConfirmed) {}
    public static boolean canConsider(Finding f){
        return f!=null&&f.path()!=null&&f.path().matches("payload\\.concepts\\[[0-2]\\]\\.[A-Za-z][A-Za-z0-9_]*")
            &&EDITORIAL_FIELDS.contains(f.path().substring(f.path().lastIndexOf('.')+1))
            &&Set.of("MAJOR","MINOR").contains(Objects.toString(f.severity(),""));
    }
    public static List<Risk> decide(String decision,String recommendation,List<Finding> outstanding,List<Risk> risks,
                                   boolean mandatoryPassed,boolean confirmed,boolean consequencesAcknowledged,String note){
        require(confirmed&&text(note,10,2000)&&outstanding!=null&&risks!=null);
        require(Set.of("ACCEPTED_STANDARD","ACCEPTED_WITH_OVERRIDE","REJECTED").contains(Objects.toString(decision,"")));
        if("REJECTED".equals(decision)){require(risks.isEmpty());return List.of();}
        require(mandatoryPassed);
        Map<String,Finding> findings=new HashMap<>();
        for(var f:outstanding){
            require(f!=null&&f.id()!=null&&!f.id().isBlank()&&f.path()!=null&&hash(f.evidenceSha256())
                &&Set.of("BLOCKER","MAJOR","MINOR").contains(Objects.toString(f.severity(),""))
                &&Set.of("PARTIAL","UNRESOLVED","DEFERRED","REGRESSION").contains(Objects.toString(f.status(),""))
                &&findings.putIfAbsent(f.id(),f)==null);
        }
        if("ACCEPTED_STANDARD".equals(decision)){
            require("PASS_ADVISORY".equals(recommendation)&&findings.isEmpty()&&risks.isEmpty());return List.of();
        }
        require("REVISION_REQUIRED".equals(recommendation)&&consequencesAcknowledged&&!findings.isEmpty()&&risks.size()==findings.size());
        Set<String> seen=new HashSet<>();
        for(var r:risks){
            require(r!=null&&r.findingId()!=null&&seen.add(r.findingId()));
            var f=findings.get(r.findingId());
            require(canConsider(f)&&f.path().equals(r.path())&&f.severity().equals(r.severity())&&f.evidenceSha256().equals(r.evidenceSha256())
                &&"EDITORIAL_DISCRETION".equals(r.category())&&r.editorialOnlyConfirmed()&&text(r.justification(),30,2000)
                &&(!"MAJOR".equals(f.severity())||r.majorConfirmed()));
        }
        return risks.stream().sorted(Comparator.comparing(Risk::findingId)).toList();
    }
    private static boolean text(String s,int min,int max){return s!=null&&s.strip().length()>=min&&s.length()<=max;}
    private static boolean hash(String s){return s!=null&&s.matches("[a-f0-9]{64}");}
    private static void require(boolean valid){if(!valid)throw new IllegalArgumentException("Director acceptance policy violation");}
}
