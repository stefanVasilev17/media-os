package com.architecturalthinking.mediaos.workflow;

import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Source proposal for actual private storage. No independent credentials or public URL.
 * Requires a provider that honors conditional CompleteMultipartUpload; compatibility must be
 * proven before release. Never fall back to unconditional overwrite. No object deletion here.
 */
final class OptionBTypedObjectStore implements OptionBPublication.Storage {
    private static final int PART=16*1024*1024;
    private final MediaObjectStore legacy;
    private final S3Client client;
    private final String bucket,providerScope;
    OptionBTypedObjectStore(MediaObjectStore legacy,S3Client client,String bucket,String providerScope){this.legacy=Objects.requireNonNull(legacy);this.client=client;this.bucket=bucket;this.providerScope=providerScope;}
    private String pinnedVersion(OptionBPublication.Blob b)throws IOException{var pin=b.requirePinned();if(!Objects.equals(bucket,pin.bucket())||!Objects.equals(providerScope,pin.providerScope()))throw new IOException("STORAGE_PROVIDER_SCOPE_DRIFT");return pin.versionId();}
    private void readable()throws IOException{if(client==null||!legacy.readable())throw new IOException("OPTION_B_STORAGE_UNAVAILABLE");}
    private static Map<String,String> metadata(OptionBPublication.Blob b){return Map.of("owner","mediaos-video","sha256",b.sha256(),"retention",b.kind().retention,"option-b-kind",b.kind().name(),"native-receipt",b.nativeReceiptSha256());}
    @Override public void stageLocked(OptionBPublication.Source s,OutputStream out)throws IOException{
        legacy.streamVideoRange(s.key(),s.sha256(),s.bytes(),0,s.bytes()-1,out);
    }
    @Override public void head(OptionBPublication.Blob b)throws IOException{
        readable();String version=pinnedVersion(b);try{var h=client.headObject(HeadObjectRequest.builder().bucket(bucket).key(b.key()).versionId(version).build());
            if(!version.equals(h.versionId())||h.contentLength()!=b.bytes()||!b.kind().contentType.equals(h.contentType())||metadata(b).entrySet().stream().anyMatch(x->!x.getValue().equals(h.metadata().get(x.getKey()))))throw new IOException("TYPED_STORAGE_MANIFEST_DRIFT");
        }catch(S3Exception ex){throw new IOException("TYPED_STORAGE_HEAD_FAILED",ex);}
    }
    @Override public OptionBPublication.StorageIdentity create(OptionBPublication.Blob b,Path p)throws IOException{
        readable();legacy.requireWritable();if(b.storageIdentity()!=null)throw new IOException("STORAGE_VERSION_ALREADY_PINNED");if(!Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)||Files.size(p)!=b.bytes()||!LosslessCanonicalMaster.sha256(p).equals(b.sha256()))throw new IOException("TYPED_UPLOAD_SOURCE_DRIFT");
        // Header is not codec verification; only the trusted native pipeline issues these Blob identities.
        try(var in=Files.newInputStream(p)){byte[] header=in.readNBytes(12);if(header.length!=12||header[4]!='f'||header[5]!='t'||header[6]!='y'||header[7]!='p')throw new IOException("TYPED_ISO_BMFF_REQUIRED");}
        String upload=null;boolean completed=false;
        try{
            upload=client.createMultipartUpload(CreateMultipartUploadRequest.builder().bucket(bucket).key(b.key()).contentType(b.kind().contentType).metadata(metadata(b)).build()).uploadId();
            if(upload==null||upload.isBlank())throw new IOException("TYPED_UPLOAD_ID_MISSING");
            List<CompletedPart> parts=new ArrayList<>();try(var in=Files.newInputStream(p)){
                long remaining=b.bytes();int n=1;while(remaining>0){int size=(int)Math.min(PART,remaining);byte[] part=in.readNBytes(size);if(part.length!=size)throw new IOException("TYPED_UPLOAD_TRUNCATED");
                    var tag=client.uploadPart(UploadPartRequest.builder().bucket(bucket).key(b.key()).uploadId(upload).partNumber(n).contentLength((long)size).build(),RequestBody.fromBytes(part)).eTag();
                    if(tag==null||tag.isBlank())throw new IOException("TYPED_UPLOAD_ETAG_MISSING");parts.add(CompletedPart.builder().partNumber(n++).eTag(tag).build());remaining-=size;}
                if(in.read()!=-1)throw new IOException("TYPED_UPLOAD_GREW");
            }
            // Conditional completion is atomic create-only. Unsupported provider -> fail closed.
            var response=client.completeMultipartUpload(CompleteMultipartUploadRequest.builder().bucket(bucket).key(b.key()).uploadId(upload).ifNoneMatch("*").multipartUpload(CompletedMultipartUpload.builder().parts(parts).build()).build());completed=true;
            return new OptionBPublication.StorageIdentity(providerScope,bucket,response.versionId());
        }catch(S3Exception ex){throw new IOException("TYPED_CREATE_ONLY_UPLOAD_FAILED",ex);}
        finally{if(upload!=null&&!completed){try{client.abortMultipartUpload(AbortMultipartUploadRequest.builder().bucket(bucket).key(b.key()).uploadId(upload).build());}catch(Exception ignored){/* orphan multipart needs operator reconciliation */}}}
    }
    @Override public void read(OptionBPublication.Blob b,OutputStream out)throws IOException{streamRange(b,0,b.bytes()-1,out);}
    void streamRange(OptionBPublication.Blob b,long start,long end,OutputStream out)throws IOException{
        head(b);String version=pinnedVersion(b);if(start<0||end<start||end>=b.bytes())throw new IOException("TYPED_RANGE_INVALID");
        for(long from=start;from<=end;){long to=Math.min(end,from+PART-1L);String range="bytes="+from+"-"+to;
            try(var in=client.getObject(GetObjectRequest.builder().bucket(bucket).key(b.key()).versionId(version).range(range).build())){
                var r=in.response();long remaining=to-from+1;if(!version.equals(r.versionId())||!Objects.equals(r.contentLength(),remaining)||!("bytes "+from+"-"+to+"/"+b.bytes()).equals(r.contentRange())||!b.kind().contentType.equals(r.contentType())||metadata(b).entrySet().stream().anyMatch(x->!x.getValue().equals(r.metadata().get(x.getKey()))))throw new IOException("TYPED_RANGE_METADATA_DRIFT");
                byte[] buffer=new byte[65536];while(remaining>0){int n=in.read(buffer,0,(int)Math.min(buffer.length,remaining));if(n<0)throw new IOException("TYPED_RANGE_TRUNCATED");out.write(buffer,0,n);remaining-=n;}if(in.read()!=-1)throw new IOException("TYPED_RANGE_TOO_LONG");
            }catch(S3Exception ex){throw new IOException("TYPED_RANGE_FAILED",ex);}from=to+1;
        }
        head(b);
    }
}
