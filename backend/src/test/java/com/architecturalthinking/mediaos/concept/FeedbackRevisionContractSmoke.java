package com.architecturalthinking.mediaos.concept;

import java.util.*;
import static com.architecturalthinking.mediaos.concept.FeedbackRevisionContract.*;

public final class FeedbackRevisionContractSmoke {
    private static int passed;
    private static final UUID A=UUID.fromString("00000000-0000-4000-8000-000000000001"), B=UUID.fromString("00000000-0000-4000-8000-000000000002");
    private static final Feedback F=new Feedback(A,"A","hook","MAJOR","Weak opening","Explain the conflict");
    private static final Finding Q=new Finding("F1","payload.concepts[0].hook","MAJOR","Weak opening","Explain the conflict","RESOLVED");
    private static void check(boolean ok){if(!ok)throw new AssertionError("Check "+(passed+1));passed++;}
    private static void rejects(Runnable r){try{r.run();throw new AssertionError("Expected rejection");}catch(IllegalArgumentException expected){passed++;}}
    public static void main(String[] args){
        check(canonicalIds(List.of(B,A)).equals(List.of(A,B)));
        rejects(()->canonicalIds(List.of(A,A)));
        rejects(()->canonicalIds(List.of()));
        rejects(()->canonicalIds(Collections.nCopies(11,A)));
        rejects(()->canonicalIds(Arrays.asList(A,null)));
        var hashes=List.of("a".repeat(64),"b".repeat(64),"c".repeat(64));
        requireBaseline(hashes,hashes);check(true);
        rejects(()->requireBaseline(hashes,List.of(hashes.get(1),hashes.get(0),hashes.get(2))));
        rejects(()->requireBaseline(List.of("x","y","z"),List.of("x","y","z")));
        requireDistinctRun(A,B);check(true);
        rejects(()->requireDistinctRun(A,A));
        rejects(()->requireDistinctRun(A,null));
        check(path(F).equals(Q.path()));
        rejects(()->path(new Feedback(A,"D","hook","MAJOR","x","y")));
        check(match(F,List.of(Q),true,new HashSet<>()).status().equals("RESOLVED"));
        rejects(()->match(F,List.of(Q),false,new HashSet<>()));
        rejects(()->match(F,List.of(Q,Q),true,new HashSet<>()));
        rejects(()->match(F,List.of(new Finding("F1",Q.path(),Q.severity(),Q.evidence(),"Other correction",Q.status())),true,new HashSet<>()));
        rejects(()->match(F,List.of(new Finding("F1","payload.concepts[1].hook",Q.severity(),Q.evidence(),Q.correction(),Q.status())),true,new HashSet<>()));
        rejects(()->match(F,List.of(Q),true,new HashSet<>(Set.of("F1"))));
        check(!match(F,List.of(new Finding("F2",Q.path(),Q.severity(),Q.evidence(),Q.correction(),"UNRESOLVED")),false,new HashSet<>()).fieldChanged());
        rejects(()->match(F,List.of(new Finding("F2",Q.path(),Q.severity(),Q.evidence(),Q.correction(),"APPROVED")),true,new HashSet<>()));
        System.out.println("PASS "+passed+"/21");
    }
}
