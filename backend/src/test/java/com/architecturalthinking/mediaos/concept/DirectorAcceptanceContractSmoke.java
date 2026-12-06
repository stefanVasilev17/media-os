package com.architecturalthinking.mediaos.concept;

import java.util.*;
import static com.architecturalthinking.mediaos.concept.DirectorAcceptanceContract.*;

public final class DirectorAcceptanceContractSmoke {
    private static final String H="a".repeat(64),NOTE="Reviewed exact concept and its evidence",WHY="The wording is acceptable for the intended audience.";
    private static final Finding MAJOR=new Finding("F1","payload.concepts[0].hook","MAJOR","PARTIAL",H);
    private static final Finding MINOR=new Finding("F2","payload.concepts[1].thumbnailConcept","MINOR","REGRESSION",H);
    private static int passed;
    private static void check(boolean b){if(!b)throw new AssertionError("Check "+(passed+1));passed++;}
    private static void rejects(Runnable r){try{r.run();throw new AssertionError("Expected rejection");}catch(IllegalArgumentException expected){passed++;}}
    private static Risk risk(Finding f,boolean major){return new Risk(f.id(),f.path(),f.severity(),"EDITORIAL_DISCRETION",f.evidenceSha256(),WHY,true,major);}
    private static List<Risk> override(List<Finding> f,List<Risk> r){return decide("ACCEPTED_WITH_OVERRIDE","REVISION_REQUIRED",f,r,true,true,true,NOTE);}
    public static void main(String[] args){
        check(decide("ACCEPTED_STANDARD","PASS_ADVISORY",List.of(),List.of(),true,true,false,NOTE).isEmpty());
        rejects(()->decide("ACCEPTED_STANDARD","PASS_ADVISORY",List.of(MAJOR),List.of(),true,true,false,NOTE));
        rejects(()->decide("ACCEPTED_STANDARD","REVISION_REQUIRED",List.of(),List.of(),true,true,false,NOTE));
        rejects(()->decide("ACCEPTED_STANDARD","PASS_ADVISORY",List.of(),List.of(),false,true,false,NOTE));
        check(override(List.of(MINOR),List.of(risk(MINOR,false))).size()==1);
        check(override(List.of(MAJOR),List.of(risk(MAJOR,true))).size()==1);
        rejects(()->override(List.of(MAJOR),List.of(risk(MAJOR,false))));
        rejects(()->override(List.of(MAJOR,MINOR),List.of(risk(MAJOR,true))));
        check(override(List.of(MAJOR,MINOR),List.of(risk(MINOR,false),risk(MAJOR,true))).getFirst().findingId().equals("F1"));
        rejects(()->override(List.of(MAJOR,MINOR),List.of(risk(MAJOR,true),risk(MAJOR,true))));
        rejects(()->override(List.of(MAJOR,MAJOR),List.of(risk(MAJOR,true),risk(MAJOR,true))));
        rejects(()->override(List.of(),List.of()));
        for(String category:List.of("UNKNOWN","TECHNICAL_ACCURACY","RESEARCH_EVIDENCE","SECURITY","AUTHORIZATION","DATA_INTEGRITY","PROTECTED_FIELD","MANDATORY_PRODUCTION_POLICY"))
            rejects(()->override(List.of(MAJOR),List.of(new Risk(MAJOR.id(),MAJOR.path(),MAJOR.severity(),category,H,WHY,true,true))));
        var blocker=new Finding("F3",MAJOR.path(),"BLOCKER","UNRESOLVED",H);
        rejects(()->override(List.of(blocker),List.of(risk(blocker,true))));
        var protectedField=new Finding("F4","payload.concepts[0].sources","MINOR","DEFERRED",H);
        rejects(()->override(List.of(protectedField),List.of(risk(protectedField,false))));
        var technical=new Finding("F5","payload.concepts[0].normalPath","MINOR","UNRESOLVED",H);
        rejects(()->override(List.of(technical),List.of(risk(technical,false))));
        rejects(()->override(List.of(MAJOR),List.of(new Risk(MAJOR.id(),MAJOR.path(),"MINOR","EDITORIAL_DISCRETION",H,WHY,true,true))));
        rejects(()->override(List.of(MAJOR),List.of(new Risk(MAJOR.id(),MAJOR.path(),MAJOR.severity(),"EDITORIAL_DISCRETION","b".repeat(64),WHY,true,true))));
        rejects(()->override(List.of(MAJOR),List.of(new Risk(MAJOR.id(),MAJOR.path(),MAJOR.severity(),"EDITORIAL_DISCRETION",H,"Too short",true,true))));
        rejects(()->override(List.of(MAJOR),List.of(new Risk(MAJOR.id(),MAJOR.path(),MAJOR.severity(),"EDITORIAL_DISCRETION",H,WHY,false,true))));
        rejects(()->decide("ACCEPTED_WITH_OVERRIDE","BLOCKED",List.of(MAJOR),List.of(risk(MAJOR,true)),true,true,true,NOTE));
        rejects(()->decide("ACCEPTED_WITH_OVERRIDE","REVISION_REQUIRED",List.of(MAJOR),List.of(risk(MAJOR,true)),true,true,false,NOTE));
        rejects(()->decide("ACCEPTED_WITH_OVERRIDE","REVISION_REQUIRED",List.of(MAJOR),List.of(risk(MAJOR,true)),false,true,true,NOTE));
        rejects(()->decide("REJECTED","BLOCKED",List.of(MAJOR),List.of(),false,false,false,NOTE));
        check(decide("REJECTED","BLOCKED",List.of(MAJOR),List.of(),false,true,false,NOTE).isEmpty());
        rejects(()->decide("REJECTED","PASS_ADVISORY",List.of(),List.of(risk(MAJOR,true)),true,true,true,NOTE));
        System.out.println("PASS "+passed+"/33");
    }
}
