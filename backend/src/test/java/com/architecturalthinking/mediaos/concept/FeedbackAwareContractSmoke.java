package com.architecturalthinking.mediaos.concept;

import java.util.*;
import static com.architecturalthinking.mediaos.concept.FeedbackAwareContract.*;

public final class FeedbackAwareContractSmoke {
    private static UUID id(int n){return new UUID(0,n);}
    private static final String A="a".repeat(64),B="b".repeat(64),C="c".repeat(64),H="d".repeat(64);
    private static final Binding PIN=new Binding(id(1),A,id(2),1,id(3),id(4),id(5),B);
    private static final Directive D=directive(id(6),"A","hook"),P=directive(id(7),"A","title");
    private static final Map<String,String> BEFORE=Map.of(D.path(),A,P.path(),B),AFTER=Map.of(D.path(),C,P.path(),B);
    private static final Journal J=new Journal(D.feedbackId(),D.path(),"CHANGED","Revised opening","Lead with conflict");
    private static final Review R=new Review(D.feedbackId(),D.path(),"RESOLVED","Clearer hook","Review sources");
    private static final Learning L=new Learning(D.feedbackId(),J.learningCandidate(),"REFINE","Limit scope","Check future hooks");
    private static final Revision REV=new Revision(PIN,List.of(D.path()),List.of(J));
    private static final Qa QA=new Qa(PIN,H,List.of(R),List.of(),List.of(),List.of(L),"PASS_ADVISORY","NOT_APPROVED");
    private static int passed;
    private static void check(boolean b){if(!b)throw new AssertionError("Check "+(passed+1));passed++;}
    private static void rejects(Runnable r){try{r.run();throw new AssertionError("Expected rejection");}catch(IllegalArgumentException e){passed++;}}
    private static Verdict run(Revision r,Qa q){return validate(PIN,List.of(D),BEFORE,AFTER,r,H,q);}
    private static Qa qa(List<Review> r,List<UUID> u,List<Regression> g,List<Learning> l,String rec,String status){return new Qa(PIN,H,r,u,g,l,rec,status);}
    public static void main(String[] args){
        check(run(REV,QA).advisoryOnly());check(!run(REV,QA).deliveryVerified());check(run(REV,QA).equals(run(REV,QA)));
        rejects(()->run(new Revision(new Binding(id(1),C,id(2),1,id(3),id(4),id(5),B),REV.changedPaths(),REV.journal()),QA));
        rejects(()->run(new Revision(new Binding(id(1),A,id(2),1,id(8),id(4),id(5),B),REV.changedPaths(),REV.journal()),QA));
        rejects(()->run(new Revision(new Binding(id(1),A,id(2),1,id(3),id(4),id(5),C),REV.changedPaths(),REV.journal()),QA));
        rejects(()->run(REV,new Qa(PIN,C,QA.reviews(),List.of(),List.of(),List.of(L),"PASS_ADVISORY","NOT_APPROVED")));
        rejects(()->validate(PIN,List.of(D),BEFORE,Map.of(D.path(),C,P.path(),C),REV,H,QA));
        rejects(()->run(new Revision(PIN,List.of(),List.of(J)),QA));
        rejects(()->run(new Revision(PIN,List.of(D.path(),D.path()),List.of(J)),QA));
        rejects(()->run(new Revision(PIN,List.of(D.path()),List.of()),QA));
        rejects(()->run(new Revision(PIN,List.of(D.path()),List.of(new Journal(id(9),D.path(),"CHANGED","Reason",null))),QA));
        rejects(()->run(REV,qa(List.of(),List.of(),List.of(),List.of(L),"PASS_ADVISORY","NOT_APPROVED")));
        rejects(()->run(REV,qa(List.of(new Review(D.feedbackId(),P.path(),"RESOLVED","Evidence","Next")),List.of(),List.of(),List.of(L),"PASS_ADVISORY","NOT_APPROVED")));
        var partial=new Review(D.feedbackId(),D.path(),"PARTIAL","Needs work","Revise again");
        rejects(()->run(REV,qa(List.of(partial),List.of(),List.of(),List.of(L),"REVISION_REQUIRED","NOT_APPROVED")));
        rejects(()->run(REV,qa(List.of(partial),List.of(D.feedbackId()),List.of(),List.of(L),"PASS_ADVISORY","NOT_APPROVED")));
        check(run(REV,qa(List.of(partial),List.of(D.feedbackId()),List.of(),List.of(L),"REVISION_REQUIRED","NOT_APPROVED")).unresolvedCount()==1);
        rejects(()->run(REV,qa(List.of(R),List.of(),List.of(new Regression(P.path(),"MAJOR","Regression")),List.of(L),"PASS_ADVISORY","NOT_APPROVED")));
        rejects(()->run(REV,qa(List.of(R),List.of(),List.of(),List.of(),"PASS_ADVISORY","NOT_APPROVED")));
        rejects(()->run(REV,qa(List.of(R),List.of(),List.of(),List.of(L),"PASS_ADVISORY","APPROVED")));
        rejects(()->run(REV,qa(List.of(R),List.of(),List.of(),List.of(new Learning(D.feedbackId(),"Tampered","REFINE","Reason","Check")),"PASS_ADVISORY","NOT_APPROVED")));
        var deferred=new Journal(P.feedbackId(),P.path(),"DEFERRED","Protected field",null);
        var review=new Review(P.feedbackId(),P.path(),"DEFERRED","Protected field","Separate review");
        check(validate(PIN,List.of(P),BEFORE,BEFORE,new Revision(PIN,List.of(),List.of(deferred)),H,qa(List.of(review),List.of(P.feedbackId()),List.of(),List.of(),"REVISION_REQUIRED","NOT_APPROVED")).unresolvedCount()==1);
        rejects(()->validate(PIN,List.of(P),BEFORE,BEFORE,new Revision(PIN,List.of(),List.of(deferred)),H,qa(List.of(new Review(P.feedbackId(),P.path(),"RESOLVED","Evidence","Next")),List.of(),List.of(),List.of(),"PASS_ADVISORY","NOT_APPROVED")));
        rejects(()->validate(PIN,List.of(D,D),BEFORE,AFTER,REV,H,QA));
        rejects(()->validateBinding(new Binding(id(1),A,id(2),1,id(3),id(4),id(4),B)));
        System.out.println("PASS "+passed+"/25");
    }
}
