package com.architecturalthinking.mediaos.concept;

import java.util.UUID;

public final class OfflineDraftIdentitySmoke {
    private static int passed;
    private static final String H="a".repeat(64);
    private static UUID id(int n){return new UUID(0,n);}
    private static void check(boolean value){if(!value)throw new AssertionError("Check "+(passed+1));passed++;}
    private static void rejects(Runnable action){try{action.run();throw new AssertionError("Expected rejection");}catch(IllegalArgumentException e){passed++;}}
    private static OfflineDraftIdentity identity(String revision,String qa){return new OfflineDraftIdentity(id(1),id(2),id(3),id(4),H,H,H,H,OfflineDraftIdentity.rawHash(revision),OfflineDraftIdentity.rawHash(qa));}
    public static void main(String[] args){
        check(OfflineDraftIdentity.rawHash("abc").equals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"));
        check(identity("{}","{}").equals(identity("{}","{}")));
        check(!identity("{}","{}").equals(identity("{ }","{}")));
        check(!identity("{}","{}").equals(identity("{}","{ }")));
        check(OfflineDraftIdentity.matchesExpected(H,H));
        check(!OfflineDraftIdentity.matchesExpected(H,"b".repeat(64)));
        check(!OfflineDraftIdentity.matchesExpected(null,H));
        rejects(()->OfflineDraftIdentity.rawHash(""));
        rejects(()->OfflineDraftIdentity.rawHash(null));
        rejects(()->OfflineDraftIdentity.rawHash("x".repeat(200001)));
        rejects(()->OfflineDraftIdentity.rawHash("é".repeat(100001)));
        rejects(()->new OfflineDraftIdentity(id(1),id(1),id(3),id(4),H,H,H,H,H,H));
        rejects(()->new OfflineDraftIdentity(id(1),id(2),id(3),id(4),"bad",H,H,H,H,H));
        System.out.println("PASS "+passed+"/13");
    }
}
