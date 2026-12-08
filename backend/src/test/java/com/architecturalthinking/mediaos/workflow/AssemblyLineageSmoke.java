package com.architecturalthinking.mediaos.workflow;

import java.util.*;
import static com.architecturalthinking.mediaos.workflow.AssemblyLineage.*;

/** Synthetic metadata only. No database rows, real approval or media objects. */
public final class AssemblyLineageSmoke {
    private static int passed;
    private static final UUID PACKAGE=UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final String A="a".repeat(64),B="b".repeat(64),C="c".repeat(64),D="d".repeat(64),COMMIT="e".repeat(40);
    private static UUID id(int i){return new UUID(0,i);}
    private static String key(UUID id){return "mediaos/media/video/v1/"+id+".mp4";}
    private static LockedShot shot(int i,int frames,long bytes){return new LockedShot(String.format(Locale.ROOT,"SHOT%02d",i),i,id(i+10),key(id(i+10)),A,bytes,frames,COMMIT,id(i+100),1,B,C,D,true,true);}
    private static final LockedShot S1=shot(1,900,4096),S2=shot(2,1200,8192),S3=shot(3,1500,16384);
    private static final List<LockedShot> LOCKS=List.of(S1,S2,S3);
    private static Review inspect(List<LockedShot> shots,Master m){return AssemblyLineage.inspect(PACKAGE,"EP008",A,3,shots,m);}
    private static final Master FILM=new Master(id(200),key(id(200)),B,32768,3,3600,id(11)+","+id(12)+","+id(13));
    private static void ok(String name,boolean value){if(!value)throw new AssertionError(name);passed++;System.out.println("PASS "+name);}
    private static void reject(String name,Runnable r){try{r.run();throw new AssertionError(name+" accepted");}catch(IllegalArgumentException ex){ok(name,true);}}
    private static LockedShot change(LockedShot s,String videoHash,String audioHash,String alignment,UUID take,String commit,boolean render,boolean voice){
        return new LockedShot(s.shotKey(),s.shotIndex(),s.renderId(),s.objectKey(),videoHash,s.bytes(),s.frames(),commit,take,s.scriptRevision(),s.narrationSha256(),audioHash,alignment,render,voice);
    }
    private static boolean blocked(Review r,String reason){return r.status().equals("BLOCKED")&&r.blockers().contains(reason)&&!r.canQueueAssembly()&&!r.canPublish();}
    public static void main(String[] args){
        Review draft=inspect(LOCKS,null), full=inspect(LOCKS,FILM);Sequence seq=draft.sequence();
        ok("complete sequence review only",draft.status().equals("ASSEMBLY_REVIEW_ONLY")&&seq!=null);
        ok("ordered UUID lineage",seq.renderIds().equals(FILM.renderIds()));
        ok("sum frame clock",seq.frames()==3600);
        ok("sum source bytes",seq.bytes()==28672);
        ok("half-open frame windows",seq.windows().equals(List.of(new Window("SHOT01",id(11),0,900),new Window("SHOT02",id(12),900,2100),new Window("SHOT03",id(13),2100,3600))));
        ok("input ordering canonical",inspect(List.of(S3,S1,S2),null).equals(draft));
        ok("repeat deterministic",inspect(LOCKS,FILM).equals(full));
        ok("master metadata only",full.status().equals("MASTER_METADATA_REVIEW_ONLY")&&full.master()!=null);
        ok("three candidate direct extracts",full.wholeShotCuts().size()==3&&full.wholeShotCuts().get(1).startFrame()==900&&full.wholeShotCuts().get(1).endFrame()==2100);
        ok("no authority from complete metadata",!full.canQueueAssembly()&&!full.canPublish()&&full.blockers().contains("MASTER_BYTES_AND_SOURCE_PIXELS_NOT_ATTESTED"));
        ok("protected EP001",blocked(AssemblyLineage.inspect(PACKAGE,"EP001",A,3,LOCKS,FILM),"PROTECTED_OR_SYNTHETIC_EPISODE"));
        ok("protected EP007",blocked(AssemblyLineage.inspect(PACKAGE,"EP007",A,3,LOCKS,FILM),"PROTECTED_OR_SYNTHETIC_EPISODE"));
        ok("EP900 rejected",blocked(AssemblyLineage.inspect(PACKAGE,"EP900",A,3,LOCKS,FILM),"PROTECTED_OR_SYNTHETIC_EPISODE"));
        ok("missing lock rejected",blocked(inspect(List.of(S1,S2),null),"INCOMPLETE_OR_EXTRA_LOCKS"));
        ok("extra lock rejected",blocked(inspect(List.of(S1,S2,S3,shot(4,100,4096)),null),"INCOMPLETE_OR_EXTRA_LOCKS"));
        ok("null lock rejected",blocked(inspect(Arrays.asList(S1,null,S3),null),"INVALID_LOCK"));
        ok("duplicate lock rejected",blocked(inspect(List.of(S1,S1,S3),null),"INVALID_OR_DUPLICATE_LOCK_SEQUENCE"));
        ok("nonconsecutive keys rejected",blocked(inspect(List.of(S1,S3,shot(4,100,4096)),null),"INVALID_OR_DUPLICATE_LOCK_SEQUENCE"));
        ok("invalid source SHA",blocked(AssemblyLineage.inspect(PACKAGE,"EP008","bad",3,LOCKS,null),"INVALID_PACKAGE_IDENTITY"));
        ok("render metadata failure",blocked(inspect(List.of(change(S1,A,C,D,S1.voiceTakeId(),COMMIT,false,true),S2,S3),null),"INVALID_RENDER_METADATA"));
        ok("voice metadata failure",blocked(inspect(List.of(change(S1,A,C,D,S1.voiceTakeId(),COMMIT,true,false),S2,S3),null),"INVALID_SELECTED_VOICE_LINEAGE"));
        ok("bad object hash",blocked(inspect(List.of(change(S1,"bad",C,D,S1.voiceTakeId(),COMMIT,true,true),S2,S3),null),"INVALID_RENDER_METADATA"));
        ok("bad audio hash",blocked(inspect(List.of(change(S1,A,"bad",D,S1.voiceTakeId(),COMMIT,true,true),S2,S3),null),"INVALID_SELECTED_VOICE_LINEAGE"));
        ok("bad commit",blocked(inspect(List.of(change(S1,A,C,D,S1.voiceTakeId(),"main",true,true),S2,S3),null),"INVALID_RENDER_METADATA"));
        ok("frame budget",blocked(inspect(List.of(shot(1,180000,4096),S2,S3),null),"ASSEMBLY_BUDGET_EXCEEDED"));
        var many=new ArrayList<LockedShot>();for(int i=1;i<=17;i++)many.add(shot(i,100,256L*1024*1024));
        ok("four GiB input cap",blocked(AssemblyLineage.inspect(PACKAGE,"EP008",A,17,many,null),"ASSEMBLY_BUDGET_EXCEEDED"));
        ok("oversized shot",blocked(inspect(List.of(shot(1,900,256L*1024*1024+1),S2,S3),null),"INVALID_RENDER_METADATA"));
        ok("video identity changes fingerprint",!inspect(List.of(change(S1,B,C,D,S1.voiceTakeId(),COMMIT,true,true),S2,S3),null).sequence().dependencySha256().equals(seq.dependencySha256()));
        ok("audio identity changes fingerprint",!inspect(List.of(change(S1,A,B,D,S1.voiceTakeId(),COMMIT,true,true),S2,S3),null).sequence().dependencySha256().equals(seq.dependencySha256()));
        ok("alignment identity changes fingerprint",!inspect(List.of(change(S1,A,C,B,S1.voiceTakeId(),COMMIT,true,true),S2,S3),null).sequence().dependencySha256().equals(seq.dependencySha256()));
        ok("take identity changes fingerprint",!inspect(List.of(change(S1,A,C,D,id(999),COMMIT,true,true),S2,S3),null).sequence().dependencySha256().equals(seq.dependencySha256()));
        ok("commit identity changes fingerprint",!inspect(List.of(change(S1,A,C,D,S1.voiceTakeId(),"f".repeat(40),true,true),S2,S3),null).sequence().dependencySha256().equals(seq.dependencySha256()));
        ok("package identity changes fingerprint",!AssemblyLineage.inspect(id(999),"EP008",A,3,LOCKS,null).sequence().dependencySha256().equals(seq.dependencySha256()));
        ok("wrong master duration rejected",inspect(LOCKS,new Master(FILM.filmId(),FILM.objectKey(),B,32768,3,3599,FILM.renderIds())).master()==null);
        ok("wrong master sequence rejected",inspect(LOCKS,new Master(FILM.filmId(),FILM.objectKey(),B,32768,3,3600,id(12)+","+id(11)+","+id(13))).master()==null);
        ok("wrong master count rejected",inspect(LOCKS,new Master(FILM.filmId(),FILM.objectKey(),B,32768,2,3600,FILM.renderIds())).master()==null);
        ok("master cannot alias source for multi-shot",inspect(LOCKS,new Master(id(11),key(id(11)),A,4096,3,3600,FILM.renderIds())).master()==null);
        ok("single-shot exact alias",AssemblyLineage.inspect(PACKAGE,"EP008",A,1,List.of(S1),new Master(id(200),S1.objectKey(),A,S1.bytes(),1,900,id(11).toString())).master()!=null);
        ok("single-shot changed bytes rejected",AssemblyLineage.inspect(PACKAGE,"EP008",A,1,List.of(S1),new Master(id(200),S1.objectKey(),A,S1.bytes()+1,1,900,id(11).toString())).master()==null);
        var large=inspect(LOCKS,new Master(FILM.filmId(),FILM.objectKey(),B,1024L*1024*1024+1,3,3600,FILM.renderIds()));
        ok("large master preserved but extraction blocked",large.master()!=null&&large.wholeShotCuts().isEmpty()&&large.blockers().contains("MASTER_EXCEEDS_DIRECT_REEL_SOURCE_BUDGET"));
        var changed=inspect(LOCKS,new Master(FILM.filmId(),FILM.objectKey(),C,32768,3,3600,FILM.renderIds()));
        ok("master SHA invalidates cut identity",!changed.wholeShotCuts().getFirst().dependencySha256().equals(full.wholeShotCuts().getFirst().dependencySha256()));
        ok("changed interval invalidates cut identity",!AssemblyLineage.cut(full.master(),0,899).dependencySha256().equals(full.wholeShotCuts().getFirst().dependencySha256()));
        reject("negative cut",()->AssemblyLineage.cut(full.master(),-1,900));
        reject("empty cut",()->AssemblyLineage.cut(full.master(),900,900));
        reject("out-of-range cut",()->AssemblyLineage.cut(full.master(),0,3601));
        reject("large master cut",()->AssemblyLineage.cut(large.master(),0,100));
        var longMaster=new MasterIdentity(id(200),A,B,6000,4096);
        reject("over 180s cut",()->AssemblyLineage.cut(longMaster,0,5401));
        ok("exact 180s boundary",AssemblyLineage.cut(longMaster,0,5400).endFrame()==5400);
        ok("immutable windows",immutable(seq.windows()));
        ok("immutable cuts",immutable(full.wholeShotCuts()));
        System.out.println("TOTAL PASS "+passed);
    }
    private static boolean immutable(List<?> list){try{list.clear();return false;}catch(UnsupportedOperationException ex){return true;}}
}
