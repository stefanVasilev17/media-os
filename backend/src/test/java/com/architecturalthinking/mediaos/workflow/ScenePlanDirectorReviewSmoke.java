package com.architecturalthinking.mediaos.workflow;

import java.util.*;
import static com.architecturalthinking.mediaos.workflow.ScenePlanDirectorReviewPolicy.*;

/** Dependency-free policy tests. No database, worker, remote service or media bytes. */
public final class ScenePlanDirectorReviewSmoke {
    private static final UUID PACKAGE=UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID R1=UUID.fromString("00000000-0000-0000-0000-000000000011");
    private static final UUID R2=UUID.fromString("00000000-0000-0000-0000-000000000012");
    private static final UUID TAKE=UUID.fromString("00000000-0000-0000-0000-000000000021");
    private static final String A="a".repeat(64),B="b".repeat(64),C="c".repeat(64),D="d".repeat(64);
    private static int passed;
    static Scope scope(List<Lock> locks){return new Scope(PACKAGE,"EP008",A,2,locks,false,false,false);}
    static Media media(String shot, UUID render){return new Media(PACKAGE,"EP008",A,shot,render,
            "mediaos/media/video/v1/"+render+".mp4",B,1024,90,"a".repeat(40),TAKE,1,A,C,D);}
    static Proof proof(Scope s,Media m){return new Proof(m,C,D,chainSha256(s));}
    static void pass(String name,boolean check){if(!check)throw new AssertionError(name);passed++;System.out.println("PASS "+name);}
    static void reject(String name,String reason,Runnable operation){try{operation.run();throw new AssertionError("Expected rejection: "+name);}
        catch(IllegalArgumentException ex){pass(name,reason.equals(ex.getMessage()));}}
    public static void main(String[] args){
        Scope empty=scope(List.of()); Media first=media("SHOT01",R1); Proof p=proof(empty,first);
        Review review=review(empty,first,p);
        pass("first review binds exact media",review.media().equals(first));
        pass("review deterministic",review.equals(review(empty,first,p)));
        confirm(review,review.reviewSha256(),true);pass("exact explicit confirmation",true);
        reject("stale review","STALE_OR_MISSING_DIRECTOR_APPROVAL",()->confirm(review,A,true));
        reject("missing confirmation","STALE_OR_MISSING_DIRECTOR_APPROVAL",()->confirm(review,review.reviewSha256(),false));
        reject("null proof","UNVERIFIED_ADMISSION_WORKER_OR_CONTINUITY",()->review(empty,first,null));
        reject("bad proof hash","UNVERIFIED_ADMISSION_WORKER_OR_CONTINUITY",()->review(empty,first,new Proof(first,"bad",D,chainSha256(empty))));
        reject("proof other media","UNVERIFIED_ADMISSION_WORKER_OR_CONTINUITY",()->review(empty,first,proof(empty,media("SHOT01",R2))));
        reject("skip shot","NOT_NEXT_SHOT",()->review(empty,media("SHOT02",R2),null));
        Scope locked=scope(List.of(new Lock("SHOT01",R1,B)));
        pass("next is shot02","SHOT02".equals(progress(locked).nextShot()));
        reject("repeat locked shot","NOT_NEXT_SHOT",()->review(locked,first,p));
        Media second=media("SHOT02",R2);
        pass("second review with verified chain",review(locked,second,proof(locked,second)).media().equals(second));
        reject("stale predecessor chain","UNVERIFIED_ADMISSION_WORKER_OR_CONTINUITY",()->review(locked,second,new Proof(second,C,D,chainSha256(empty))));
        reject("render ID reused","INVALID_RENDER_IDENTITY",()->review(locked,media("SHOT02",R1),proof(locked,media("SHOT02",R1))));
        reject("noncontiguous locks","INVALID_LOCK_SEQUENCE",()->progress(scope(List.of(new Lock("SHOT02",R2,B)))));
        reject("duplicate render locks","INVALID_LOCK_SEQUENCE",()->progress(scope(List.of(new Lock("SHOT01",R1,B),new Lock("SHOT02",R1,B)))));
        Scope all=scope(List.of(new Lock("SHOT01",R1,B),new Lock("SHOT02",R2,B)));
        pass("complete chain has no next shot",progress(all).complete()&&progress(all).nextShot()==null);
        reject("no review after complete","NOT_NEXT_SHOT",()->review(all,second,null));
        reject("active shared work","ACTIVE_SHARED_RENDER_WORK",()->review(new Scope(PACKAGE,"EP008",A,2,List.of(),false,true,false),first,p));
        reject("film protected","PROTECTED_DOWNSTREAM",()->review(new Scope(PACKAGE,"EP008",A,2,List.of(),true,false,false),first,p));
        reject("legacy approval protected","PROTECTED_DOWNSTREAM",()->review(new Scope(PACKAGE,"EP008",A,2,List.of(),false,false,true),first,p));
        for(int i=1;i<=7;i++){String episode=String.format(Locale.ROOT,"EP%03d",i);reject("protect "+episode,"INVALID_OR_PROTECTED_PACKAGE",()->progress(new Scope(PACKAGE,episode,A,2,List.of(),false,false,false)));}
        reject("synthetic EP900","INVALID_OR_PROTECTED_PACKAGE",()->progress(new Scope(PACKAGE,"EP900",A,2,List.of(),false,false,false)));
        reject("invalid inventory","INVALID_LOCK_INVENTORY",()->progress(new Scope(PACKAGE,"EP008",A,41,List.of(),false,false,false)));
        Scope changed=scope(List.of(new Lock("SHOT01",R1,C)));
        pass("changed predecessor hash changes chain",!chainSha256(locked).equals(chainSha256(changed)));
        pass("changed plan invalidates approval",!review.reviewSha256().equals(review(empty,first,new Proof(first,A,D,chainSha256(empty))).reviewSha256()));
        pass("changed worker receipt invalidates approval",!review.reviewSha256().equals(review(empty,first,new Proof(first,C,A,chainSha256(empty))).reviewSha256()));
        Media drift=new Media(PACKAGE,"EP008",A,"SHOT01",R1,first.objectKey(),B,1024,90,first.sourceCommit(),TAKE,2,A,C,D);
        pass("voice revision changes review hash",!review.reviewSha256().equals(review(empty,drift,proof(empty,drift)).reviewSha256()));
        Media foreign=new Media(UUID.randomUUID(),"EP008",A,"SHOT01",R1,first.objectKey(),B,1024,90,first.sourceCommit(),TAKE,1,A,C,D);
        reject("foreign package","PACKAGE_SOURCE_MISMATCH",()->review(empty,foreign,null));
        Media large=new Media(PACKAGE,"EP008",A,"SHOT01",R1,first.objectKey(),B,1024,9001,first.sourceCommit(),TAKE,1,A,C,D);
        reject("frame cap","INVALID_RENDER_IDENTITY",()->review(empty,large,null));
        Media badKey=new Media(PACKAGE,"EP008",A,"SHOT01",R1,"foreign.mp4",B,1024,90,first.sourceCommit(),TAKE,1,A,C,D);
        reject("foreign storage key","INVALID_RENDER_IDENTITY",()->review(empty,badKey,null));
        System.out.println("TOTAL="+passed+" PASS; policy only");
    }
}
