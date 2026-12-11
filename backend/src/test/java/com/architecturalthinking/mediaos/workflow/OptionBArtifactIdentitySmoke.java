package com.architecturalthinking.mediaos.workflow;
import java.util.UUID;
import static com.architecturalthinking.mediaos.workflow.OptionBPublication.*;
/** Focused new identity checks; does not execute old media suites. */
public class OptionBArtifactIdentitySmoke {
    public static void main(String[] args){
        UUID pkg=UUID.randomUUID(),request=UUID.randomUUID();String a=digest("durable admission");
        UUID id=artifactIdentity(Kind.CANONICAL,pkg,request,a);
        if(!id.equals(artifactIdentity(Kind.CANONICAL,pkg,request,a))||id.version()!=8||id.variant()!=2)throw new AssertionError("unstable identity");
        System.out.println("PASS 1 deterministic identity from identical durable inputs (pure reconstruction)");
        if(id.equals(artifactIdentity(Kind.CANONICAL,pkg,request,digest("different admission")))||id.equals(artifactIdentity(Kind.REEL,pkg,request,a))||id.equals(artifactIdentity(Kind.CANONICAL,UUID.randomUUID(),request,a)))throw new AssertionError("namespace collision");
        System.out.println("PASS 2 admission, kind and package domain separation");
        if(Kind.CANONICAL.key(id).equals(Kind.PLAYBACK.key(id))||!Kind.CANONICAL.key(id).endsWith(".mov")||!Kind.PLAYBACK.key(id).endsWith(".mp4"))throw new AssertionError("wrong typed keys");
        System.out.println("PASS 3 distinct canonical and playback object keys for same durable film identity");
        try{artifactIdentity(Kind.CANONICAL,pkg,request,"bad");throw new AssertionError("invalid digest accepted");}catch(IllegalStateException expected){System.out.println("PASS 4 malformed admission digest refused");}
        System.out.println("TOTAL=4 PASS; deterministic key derivation only; no storage or database operations");
    }
}
