package com.architecturalthinking.mediaos.workflow;

import java.io.*;
import java.nio.*;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

/** Restricted, packet-preserving AAC-LC assembly. No re-encoding or modification of LOCKED inputs.
 * Interior edit boundaries must align to AAC access units; the strict native PCM verifier
 * remains mandatory (AAC decoder state, including PNS, can still make a join unsafe).
 * Supports nonfragmented MP4 with one H264 and one AAC track and a single exact source edit.
 */
final class GenericAacEditListJoiner {
    private static final long AUDIO_RATE=48000, AAC_FRAME=1024, MOVIE_SCALE=720000, MAX_MOOV=32L*1024*1024;
    private static final long UINT32_MAX=0xffff_ffffL;
    private GenericAacEditListJoiner(){}
    record Box(String type,int pos,int size){int end(){return Math.addExact(pos,size);}}
    record Top(String type,long pos,long size,int header){long end(){return Math.addExact(pos,size);}}
    record Movie(List<Top> top,Top moov,byte[] metadata,Box root,Box mvhd,List<Box> tracks,Box audio,Box video){}
    record Edit(long duration,long mediaTime){}
    record PacketInventory(long packets,long samples,String sha256){}
    record Source(long samples,long codedPackets,String config,String channels){}

    static void join(Path directory,List<Ep004LosslessFilmAssembler.LockedShot> locks,boolean mixedConfig,Path output)
            throws IOException,InterruptedException {
        if(locks.size()<2||locks.size()>40||!output.equals(directory.resolve("full-video.mp4"))||Files.exists(output))
            throw new IOException("Invalid fresh multi-SHOT join request.");
        var edits=new ArrayList<Edit>();var expectedDigest=digest();
        StringBuilder sequence=new StringBuilder();long packetBase=0,totalFrames=0,previousMicros=0;
        String config=null,channels=null;
        Path audio=directory.resolve("locked-aac.adts"),raw=directory.resolve("untrimmed-master.mp4"),list=directory.resolve("video-sequence.txt");
        try(OutputStream joined=new BufferedOutputStream(Files.newOutputStream(audio,StandardOpenOption.CREATE_NEW))){
            for(int i=0;i<locks.size();i++){
                int ordinal=i+1;long samples=Math.multiplyExact((long)locks.get(i).frames(),1600);
                // FFmpeg and common players do not reliably trim a partial decoded AAC access unit
                // at an interior edit. Do not mask the overlap with resampling, padding or a tolerance.
                if(i<locks.size()-1&&samples%AAC_FRAME!=0)throw new IOException("Interior AAC edit is not packet aligned at SHOT "+ordinal+"; exact playback not supported.");
                String shot=String.format(Locale.ROOT,"shot%02d.mp4",ordinal);Path input=directory.resolve(shot);
                Source source=inspectSource(input,samples,directory.resolve("source-aac-packets-"+ordinal+".txt"),expectedDigest);
                if(config!=null&&(!config.equals(source.config())||!channels.equals(source.channels())))throw new IOException("AAC decoder configuration changed between LOCKED sources.");
                config=source.config();channels=source.channels();
                edits.add(new Edit(Math.multiplyExact(samples,MOVIE_SCALE/AUDIO_RATE),Math.addExact(packetBase,AAC_FRAME)));
                packetBase=Math.addExact(packetBase,Math.multiplyExact(source.codedPackets(),AAC_FRAME));
                Path part=directory.resolve("aac-part-"+ordinal+".adts");
                try{
                    Ep004LosslessFilmAssembler.run(List.of("ffmpeg","-hide_banner","-nostdin","-v","error","-xerror","-ignore_editlist","1","-i",input.toString(),"-map","0:a:0","-c:a","copy","-f","adts","-n",part.toString()),directory.resolve("aac-extract-"+ordinal+".log"),120);
                    try(InputStream in=Files.newInputStream(part)){in.transferTo(joined);}
                }finally{Files.deleteIfExists(part);}
                String video=String.format(Locale.ROOT,"video-only%02d.mp4",ordinal);
                Ep004LosslessFilmAssembler.run(List.of("ffmpeg","-hide_banner","-nostdin","-v","error","-xerror","-i",input.toString(),"-map","0:v:0","-an","-c:v","copy","-video_track_timescale","90000","-movie_timescale",Long.toString(MOVIE_SCALE),"-n",directory.resolve(video).toString()),directory.resolve("video-only-"+ordinal+".log"),120);
                totalFrames=Math.addExact(totalFrames,locks.get(i).frames());
                // Round cumulative time, not each shot independently. This bounds accumulated
                // concat demuxer microsecond error to < 1 us, even at 40 nonintegral-second shots.
                long micros=(Math.multiplyExact(totalFrames,1_000_000L)+15)/30;
                long duration=micros-previousMicros;previousMicros=micros;
                sequence.append("file '").append(video).append("'\n").append("duration ").append(duration/1_000_000).append('.').append(String.format(Locale.ROOT,"%06d",duration%1_000_000)).append('\n');
            }
        }
        Files.writeString(list,sequence,StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW);
        try{
            Ep004LosslessFilmAssembler.run(List.of("ffmpeg","-hide_banner","-nostdin","-v","error","-xerror","-f","concat","-safe","1","-auto_convert","1","-i",list.toString(),"-f","aac","-i",audio.toString(),"-map","0:v:0","-map","1:a:0","-c","copy","-tag:v",mixedConfig?"avc3":"avc1","-video_track_timescale","90000","-movie_timescale",Long.toString(MOVIE_SCALE),"-use_editlist","1","-n",raw.toString()),directory.resolve("raw-assembly.log"),180);
        }finally{
            Files.deleteIfExists(audio);
            for(int i=1;i<=locks.size();i++)Files.deleteIfExists(directory.resolve(String.format(Locale.ROOT,"video-only%02d.mp4",i)));
        }
        try{
            long duration=Math.multiplyExact(totalFrames,MOVIE_SCALE/30);
            rewriteFastStart(raw,output,edits,duration,packetBase);
            var actualDigest=digest();var actual=packets(output,directory.resolve("master-aac-packets.txt"),actualDigest,false);
            if(actual.packets()!=packetBase/AAC_FRAME||actual.samples()!=packetBase||!MessageDigest.isEqual(expectedDigest.digest(),actualDigest.digest()))
                throw new IOException("Original AAC access-unit bytes/order changed during remux.");
            Map<String,String> track=clock(output,"a:0",directory.resolve("master-audio-clock.txt"));
            if(!"0".equals(track.get("start_pts"))||!"1/48000".equals(track.get("time_base"))||!Long.toString(totalFrames*1600).equals(track.get("duration_ts")))
                throw new IOException("Master AAC edit-list presentation duration mismatch.");
            GenericMasterAudioVerifier.verify(directory,locks.stream().map(Ep004LosslessFilmAssembler.LockedShot::frames).toList(),output);
        }finally{Files.deleteIfExists(raw);}
    }

    private static Source inspectSource(Path path,long samples,Path receipt,MessageDigest expected)throws IOException,InterruptedException{
        var a=Ep004LosslessFilmAssembler.probe(path,"a:0");
        if(!"aac".equals(a.get("codec_name"))||!"LC".equals(a.get("profile"))||!"48000".equals(a.get("sample_rate"))||!List.of("1","2").contains(a.get("channels"))||a.get("extradata_hash")==null)
            throw new IOException("Expected explicit AAC-LC decoder configuration at 48 kHz.");
        Map<String,String> track=clock(path,"a:0",receipt.resolveSibling(receipt.getFileName()+".clock"));
        if(!"1/48000".equals(track.get("time_base"))||!"0".equals(track.get("start_pts"))||!Long.toString(samples).equals(track.get("duration_ts")))
            throw new IOException("Source audio duration does not match LOCKED video sample clock.");
        Movie m=readMovie(path);byte[] b=m.metadata();
        long movieScale=timescale(b,m.mvhd()),mediaScale=timescale(b,child(b,child(b,m.audio(),"mdia"),"mdhd"));
        if(mediaScale!=AUDIO_RATE)throw new IOException("Source audio media timescale is not 48 kHz.");
        List<Edit> edits=readEdits(b,m.audio());
        if(edits.size()!=1||edits.getFirst().mediaTime()!=AAC_FRAME||Math.multiplyExact(edits.getFirst().duration(),AUDIO_RATE)!=Math.multiplyExact(samples,movieScale))
            throw new IOException("Unsupported source AAC edit/priming contract.");
        PacketInventory inventory=packets(path,receipt,expected,true);
        long count=(Math.addExact(samples,AAC_FRAME)+AAC_FRAME-1)/AAC_FRAME;
        if(inventory.packets()!=count||inventory.samples()!=samples+AAC_FRAME)
            throw new IOException("Source AAC access-unit count or coded duration is ambiguous.");
        return new Source(samples,count,a.get("extradata_hash"),a.get("channels"));
    }
    private static Map<String,String> clock(Path input,String stream,Path log)throws IOException,InterruptedException{
        Ep004LosslessFilmAssembler.run(List.of("ffprobe","-v","error","-select_streams",stream,"-show_entries","stream=time_base,start_pts,duration_ts","-of","default=nw=1",input.toString()),log,90);
        Map<String,String> result=new HashMap<>();for(String line:Files.readAllLines(log)){int i=line.indexOf('=');if(i>0)result.put(line.substring(0,i),line.substring(i+1));}return result;
    }
    private static PacketInventory packets(Path input,Path log,MessageDigest hash,boolean source)throws IOException,InterruptedException{
        Ep004LosslessFilmAssembler.run(List.of("ffprobe","-v","error","-ignore_editlist","1","-select_streams","a:0","-show_packets","-show_entries","packet=pts,duration,data_hash","-show_data_hash","sha256","-of","compact=p=0:nk=0",input.toString()),log,120);
        long count=0,end=0,previousDuration=AAC_FRAME;var own=digest();
        try(var lines=Files.lines(log)){
            var iterator=lines.iterator();while(iterator.hasNext()){
                String line=iterator.next();if(line.isBlank())continue;
                var p=new HashMap<String,String>();for(String field:line.split("\\|")){int eq=field.indexOf('=');if(eq>0)p.put(field.substring(0,eq),field.substring(eq+1));}
                long pts=Long.parseLong(p.getOrDefault("pts","-1")),duration=Long.parseLong(p.getOrDefault("duration","-1"));String d=p.get("data_hash");
                if(count>=282000||pts!=count*AAC_FRAME||previousDuration!=AAC_FRAME||duration<1||duration>AAC_FRAME||(!source&&duration!=AAC_FRAME)||d==null||!d.matches("SHA256:[a-f0-9]{64}"))
                    throw new IOException("Unsupported AAC packet timeline or missing packet digest.");
                byte[] data=HexFormat.of().parseHex(d.substring(7));hash.update(data);own.update(data);count++;end=pts+duration;previousDuration=duration;
            }
        }catch(NumberFormatException e){throw new IOException("Invalid AAC packet metadata.",e);}
        if(count==0)throw new IOException("Missing coded AAC packets.");return new PacketInventory(count,end,HexFormat.of().formatHex(own.digest()));
    }
    private static MessageDigest digest(){try{return MessageDigest.getInstance("SHA-256");}catch(NoSuchAlgorithmException impossible){throw new IllegalStateException(impossible);}}

    /** Modify only the newly muxed metadata. Relocate the rewritten moov before mdat,
     * updating stco/co64 with checked offsets. Audio/video packet payloads are untouched. */
    private static void rewriteFastStart(Path input,Path output,List<Edit> edits,long duration,long codedDuration)throws IOException{
        Movie m=readMovie(input);byte[] b=m.metadata();
        if(!m.top().stream().map(Top::type).toList().equals(List.of("ftyp","free","mdat","moov")))throw new IOException("Unexpected temporary MP4 top-level layout.");
        Top ftyp=m.top().get(0),mdat=m.top().get(2);
        if(timescale(b,m.mvhd())!=MOVIE_SCALE||timescale(b,child(b,child(b,m.audio(),"mdia"),"mdhd"))!=AUDIO_RATE)throw new IOException("Unexpected temporary MP4 timescales.");
        Box audioMdhd=child(b,child(b,m.audio(),"mdia"),"mdhd");
        if(duration(b,audioMdhd)!=codedDuration)throw new IOException("Temporary coded AAC duration changed.");
        List<Edit> old=readEdits(b,m.audio());if(old.size()!=1||old.getFirst().mediaTime()!=0||old.getFirst().duration()!=codedDuration*(MOVIE_SCALE/AUDIO_RATE))throw new IOException("Temporary audio track is not an untrimmed AAC timeline.");
        Box edts=child(b,m.audio(),"edts"),elst=child(b,edts,"elst");
        if(children(b,edts).size()!=1)throw new IOException("Unexpected audio edit container.");
        ByteBuffer replacement=ByteBuffer.allocate(16+20*edits.size()).order(ByteOrder.BIG_ENDIAN);
        replacement.putInt(replacement.capacity()).put("elst".getBytes(StandardCharsets.US_ASCII)).putInt(0x01000000).putInt(edits.size());
        long sum=0,previousEnd=0;for(Edit e:edits){long mediaLength=e.duration()/(MOVIE_SCALE/AUDIO_RATE);if(e.duration()%(MOVIE_SCALE/AUDIO_RATE)!=0||e.mediaTime()<previousEnd||e.mediaTime()+mediaLength>codedDuration)throw new IOException("Invalid AAC edit bounds.");replacement.putLong(e.duration()).putLong(e.mediaTime()).putInt(65536);sum=Math.addExact(sum,e.duration());previousEnd=e.mediaTime()+mediaLength;}
        if(sum!=duration)throw new IOException("AAC edit durations do not cover the master.");
        setDuration(b,m.mvhd(),duration);setDuration(b,child(b,m.audio(),"tkhd"),duration);
        if(duration(b,child(b,m.video(),"tkhd"))!=duration)throw new IOException("Video track duration is not exact before audio edits.");
        int delta=replacement.capacity()-elst.size();for(Box box:List.of(m.root(),m.audio(),edts))putInt(b,box.pos(),Math.addExact(box.size(),delta));
        byte[] rebuilt=new byte[Math.addExact(b.length,delta)];System.arraycopy(b,0,rebuilt,0,elst.pos());System.arraycopy(replacement.array(),0,rebuilt,elst.pos(),replacement.capacity());System.arraycopy(b,elst.end(),rebuilt,elst.pos()+replacement.capacity(),b.length-elst.end());
        Box root=new Box("moov",0,rebuilt.length);
        for(Box trak:children(rebuilt,root).stream().filter(x->x.type().equals("trak")).toList()){
            Box stbl=child(rebuilt,child(rebuilt,child(rebuilt,trak,"mdia"),"minf"),"stbl");
            var offsets=children(rebuilt,stbl).stream().filter(x->List.of("stco","co64").contains(x.type())).toList();if(offsets.size()!=1)throw new IOException("Missing unique chunk-offset table.");
            Box table=offsets.getFirst();int width=table.type().equals("stco")?4:8;int count=getInt(rebuilt,table.pos()+12);
            if(count<1||16L+(long)count*width!=table.size())throw new IOException("Invalid chunk-offset table.");
            for(int i=0;i<count;i++){int p=table.pos()+16+i*width;long oldOffset=width==4?Integer.toUnsignedLong(getInt(rebuilt,p)):getLong(rebuilt,p);if(oldOffset<mdat.pos()+mdat.header()||oldOffset>=mdat.end())throw new IOException("Chunk offset outside media payload.");long value=Math.addExact(oldOffset,rebuilt.length);if(width==4){if(value>UINT32_MAX)throw new IOException("Faststart offset requires unsupported stco expansion.");putInt(rebuilt,p,(int)value);}else putLong(rebuilt,p,value);}
        }
        try(FileChannel from=FileChannel.open(input,StandardOpenOption.READ);FileChannel to=FileChannel.open(output,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE)){
            transfer(from,to,0,ftyp.size());ByteBuffer metadata=ByteBuffer.wrap(rebuilt);while(metadata.hasRemaining())to.write(metadata);transfer(from,to,ftyp.end(),m.moov().pos()-ftyp.end());
        }
    }
    private static void transfer(FileChannel from,FileChannel to,long pos,long len)throws IOException{while(len>0){long n=from.transferTo(pos,Math.min(len,16L*1024*1024),to);if(n<=0)throw new EOFException("Short MP4 metadata relocation.");pos+=n;len-=n;}}
    private static Movie readMovie(Path path)throws IOException{
        try(FileChannel f=FileChannel.open(path,StandardOpenOption.READ)){
            List<Top> top=new ArrayList<>();long size=f.size();
            for(long p=0;p<size;){if(top.size()>32||size-p<8)throw new IOException("Invalid top-level MP4 box inventory.");ByteBuffer h=ByteBuffer.allocate(16);read(f,h,p,8);long n=Integer.toUnsignedLong(h.getInt(0));String type=type(h.array(),4);int header=8;if(n==1){read(f,h,p,16);n=h.getLong(8);header=16;}if(n<header||n>size-p||type.equals("moof"))throw new IOException("Unsupported top-level MP4 structure.");top.add(new Top(type,p,n,header));p+=n;}
            var moovs=top.stream().filter(x->x.type().equals("moov")).toList();if(moovs.size()!=1||moovs.getFirst().header()!=8||moovs.getFirst().size()>MAX_MOOV)throw new IOException("Missing bounded nonfragmented movie metadata.");Top moov=moovs.getFirst();ByteBuffer data=ByteBuffer.allocate(Math.toIntExact(moov.size()));read(f,data,moov.pos(),data.capacity());byte[] b=data.array();Box root=new Box("moov",0,b.length);List<Box> tracks=children(b,root).stream().filter(x->x.type().equals("trak")).toList();
            if(tracks.size()!=2||children(b,root).stream().anyMatch(x->x.type().equals("mvex")))throw new IOException("Only two-track nonfragmented MP4 is supported.");Box audio=null,video=null;for(Box t:tracks){Box handler=child(b,child(b,t,"mdia"),"hdlr");if(handler.size()<24)throw new IOException("Invalid track handler.");String kind=type(b,handler.pos()+16);if("soun".equals(kind)&&audio==null)audio=t;else if("vide".equals(kind)&&video==null)video=t;else throw new IOException("Unexpected track handler.");}if(audio==null||video==null)throw new IOException("Missing audio or video track.");return new Movie(List.copyOf(top),moov,b,root,child(b,root,"mvhd"),tracks,audio,video);
        }
    }
    private static void read(FileChannel f,ByteBuffer b,long pos,int n)throws IOException{b.clear();b.limit(n);while(b.hasRemaining()){int read=f.read(b,pos+b.position());if(read<=0)throw new EOFException("Truncated MP4 box.");}b.flip();}
    private static List<Box> children(byte[] b,Box parent)throws IOException{List<Box> boxes=new ArrayList<>();for(int p=parent.pos()+8;p<parent.end();){if(parent.end()-p<8||boxes.size()>256)throw new IOException("Invalid nested MP4 box inventory.");long n=Integer.toUnsignedLong(getInt(b,p));if(n<8||n>parent.end()-p)throw new IOException("Unsupported nested MP4 box size.");boxes.add(new Box(type(b,p+4),p,(int)n));p+=n;}return boxes;}
    private static Box child(byte[] b,Box parent,String type)throws IOException{var found=children(b,parent).stream().filter(x->x.type().equals(type)).toList();if(found.size()!=1)throw new IOException("Missing unique "+type+" MP4 box.");return found.getFirst();}
    private static List<Edit> readEdits(byte[] b,Box trak)throws IOException{Box elst=child(b,child(b,trak,"edts"),"elst");int ver=version(b,elst);if(elst.size()<16)throw new IOException("Truncated edit list.");int count=getInt(b,elst.pos()+12),width=ver==0?12:20;if(count<1||count>40||16L+(long)count*width!=elst.size())throw new IOException("Invalid edit list size.");List<Edit> result=new ArrayList<>();for(int i=0;i<count;i++){int p=elst.pos()+16+i*width;long duration=ver==0?Integer.toUnsignedLong(getInt(b,p)):getLong(b,p),media=ver==0?getInt(b,p+4):getLong(b,p+8);if(duration<=0||getInt(b,p+width-4)!=65536)throw new IOException("Unsupported edit rate/duration.");result.add(new Edit(duration,media));}return List.copyOf(result);}
    private static int version(byte[] b,Box box)throws IOException{if(box.size()<12)throw new IOException("Truncated full box.");int v=b[box.pos()+8]&255;if(v!=0&&v!=1)throw new IOException("Unsupported full box version.");return v;}
    private static long timescale(byte[] b,Box box)throws IOException{int offset=version(b,box)==0?20:28;if(box.size()<offset+4)throw new IOException("Truncated timescale.");long value=Integer.toUnsignedLong(getInt(b,box.pos()+offset));if(value<1)throw new IOException("Invalid MP4 timescale.");return value;}
    private static int durationOffset(byte[] b,Box box)throws IOException{boolean track=box.type().equals("tkhd");int v=version(b,box),offset=v==0?(track?28:24):(track?36:32);if(box.size()<offset+(v==0?4:8))throw new IOException("Truncated duration field.");return box.pos()+offset;}
    private static long duration(byte[] b,Box box)throws IOException{int p=durationOffset(b,box);return version(b,box)==0?Integer.toUnsignedLong(getInt(b,p)):getLong(b,p);}
    private static void setDuration(byte[] b,Box box,long duration)throws IOException{int p=durationOffset(b,box);if(duration<1)throw new IOException("Invalid duration.");if(version(b,box)==0){if(duration>UINT32_MAX)throw new IOException("Duration requires unsupported header expansion.");putInt(b,p,(int)duration);}else putLong(b,p,duration);}
    private static String type(byte[] b,int pos){return new String(b,pos,4,StandardCharsets.US_ASCII);}
    private static int getInt(byte[] b,int pos){return ByteBuffer.wrap(b,pos,4).getInt();}
    private static long getLong(byte[] b,int pos){return ByteBuffer.wrap(b,pos,8).getLong();}
    private static void putInt(byte[] b,int pos,int value){ByteBuffer.wrap(b,pos,4).putInt(value);}
    private static void putLong(byte[] b,int pos,long value){ByteBuffer.wrap(b,pos,8).putLong(value);}
}
