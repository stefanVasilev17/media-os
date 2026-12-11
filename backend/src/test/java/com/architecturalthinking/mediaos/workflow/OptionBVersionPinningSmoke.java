package com.architecturalthinking.mediaos.workflow;

import java.io.*;
import java.lang.reflect.Proxy;
import java.nio.file.*;
import java.util.*;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import static com.architecturalthinking.mediaos.workflow.OptionBPublication.*;

public final class OptionBVersionPinningSmoke {
    private static int passed;
    private static final String SCOPE=digest("test-provider"),BUCKET="test-bucket",VERSION="approved-version";
    private static final byte[] ORIGINAL=new byte[1024];
    private static final Map<String,String> METADATA=new HashMap<>();
    private static String completionVersion=VERSION,headVersion=VERSION,getVersion=VERSION;
    private static boolean corrupt,missing;
    private static int gets,heads,completions,aborts;
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);System.out.println("PASS "+(++passed)+" "+name);}
    interface Checked{void run()throws Exception;}
    private static void reject(String name,Checked checked)throws Exception{try{checked.run();throw new AssertionError("Expected rejection: "+name);}catch(IOException|IllegalStateException expected){check(true,name);}}
    public static void main(String[] args)throws Exception{
        ORIGINAL[4]='f';ORIGINAL[5]='t';ORIGINAL[6]='y';ORIGINAL[7]='p';
        Path file=Files.createTempFile("option-b-pin-",".mov");Files.write(file,ORIGINAL);
        UUID id=UUID.randomUUID();Blob unpinned=new Blob(Kind.CANONICAL,id,Kind.CANONICAL.key(id),LosslessCanonicalMaster.sha256(file),ORIGINAL.length,1,2,digest("native-receipt"));
        METADATA.put("owner","mediaos-video");METADATA.put("sha256",unpinned.sha256());METADATA.put("retention",Kind.CANONICAL.retention);METADATA.put("option-b-kind","CANONICAL");METADATA.put("native-receipt",unpinned.nativeReceiptSha256());
        MediaObjectStore legacy=org.mockito.Mockito.mock(MediaObjectStore.class);
        org.mockito.Mockito.when(legacy.readable()).thenReturn(true);
        S3Client sdk=(S3Client)Proxy.newProxyInstance(S3Client.class.getClassLoader(),new Class<?>[]{S3Client.class},(p,m,a)->switch(m.getName()){
            case "createMultipartUpload" -> CreateMultipartUploadResponse.builder().uploadId("synthetic-upload").build();
            case "uploadPart" -> UploadPartResponse.builder().eTag("synthetic-etag").build();
            case "completeMultipartUpload" -> {var r=(CompleteMultipartUploadRequest)a[0];if(!"*".equals(r.ifNoneMatch()))throw new AssertionError("not conditional create");completions++;yield CompleteMultipartUploadResponse.builder().versionId(completionVersion).build();}
            case "abortMultipartUpload" -> {aborts++;yield AbortMultipartUploadResponse.builder().build();}
            case "headObject" -> {var r=(HeadObjectRequest)a[0];if(!VERSION.equals(r.versionId())||!BUCKET.equals(r.bucket()))throw new AssertionError("unpinned HEAD");heads++;if(missing)throw NoSuchKeyException.builder().message("pinned version unavailable").build();yield HeadObjectResponse.builder().versionId(headVersion).contentLength((long)ORIGINAL.length).contentType("video/quicktime").metadata(METADATA).build();}
            case "getObject" -> {var r=(GetObjectRequest)a[0];if(!VERSION.equals(r.versionId())||!BUCKET.equals(r.bucket()))throw new AssertionError("unpinned GET");gets++;String[] range=r.range().substring(6).split("-");int from=Integer.parseInt(range[0]),to=Integer.parseInt(range[1]);byte[] bytes=Arrays.copyOfRange(ORIGINAL,from,to+1);if(corrupt)bytes[0]^=1;yield new ResponseInputStream<>(GetObjectResponse.builder().versionId(getVersion).contentLength((long)bytes.length).contentRange("bytes "+from+"-"+to+"/"+ORIGINAL.length).contentType("video/quicktime").metadata(METADATA).build(),new ByteArrayInputStream(bytes));}
            default -> throw new AssertionError("Unexpected SDK call: "+m.getName());
        });
        OptionBTypedObjectStore store=new OptionBTypedObjectStore(legacy,sdk,BUCKET,SCOPE);
        try{
            reject("unpinned HEAD refused before network",()->store.head(unpinned));check(heads==0,"no unpinned HEAD request");
            Blob pinned=publishBlob(unpinned,file,store,()->{});check(pinned.requirePinned().versionId().equals(VERSION)&&completions==1&&gets==1,"conditional completion -> exact pinned full readback");
            var output=new ByteArrayOutputStream();store.streamRange(pinned,0,511,output);store.streamRange(pinned,512,1023,output);check(Arrays.equals(ORIGINAL,output.toByteArray()),"separate ranges use same approved version");
            var mapper=new com.fasterxml.jackson.databind.ObjectMapper();String json=mapper.writeValueAsString(pinned);check(mapper.readValue(json,Blob.class).equals(pinned),"storage version bound into serialized immutable payload");
            headVersion="replaced";reject("different response HEAD version denied",()->store.head(pinned));headVersion=VERSION;
            getVersion="replaced";reject("different response GET version denied",()->store.streamRange(pinned,0,31,OutputStream.nullOutputStream()));getVersion=VERSION;
            missing=true;reject("deleted pinned version fails without fallback",()->store.head(pinned));missing=false;
            reject("wrong provider scope denied",()->store.head(unpinned.pin(new StorageIdentity(digest("other"),BUCKET,VERSION))));
            reject("wrong bucket denied",()->store.head(unpinned.pin(new StorageIdentity(SCOPE,"other-bucket",VERSION))));
            completionVersion="null";reject("null completion version refuses publication",()->publishBlob(unpinned,file,store,()->{}));check(aborts==0,"completed unknown version retained for reconciliation");completionVersion=VERSION;
            corrupt=true;reject("same-size corrupt version full readback refused",()->publishBlob(unpinned,file,store,()->{}));corrupt=false;
            reject("duplicate already-pinned publication refused",()->publishBlob(pinned,file,store,()->{}));
            reject("receipt insert guard refuses missing transaction",OptionBReceiptRepository::requireWriteTransaction);
            try{
                org.springframework.transaction.support.TransactionSynchronizationManager.setActualTransactionActive(true);
                org.springframework.transaction.support.TransactionSynchronizationManager.setCurrentTransactionIsolationLevel(java.sql.Connection.TRANSACTION_READ_COMMITTED);
                reject("receipt insert guard refuses read committed",OptionBReceiptRepository::requireWriteTransaction);
                org.springframework.transaction.support.TransactionSynchronizationManager.setCurrentTransactionIsolationLevel(java.sql.Connection.TRANSACTION_SERIALIZABLE);
                org.springframework.transaction.support.TransactionSynchronizationManager.setCurrentTransactionReadOnly(true);
                reject("receipt insert guard refuses read-only transaction",OptionBReceiptRepository::requireWriteTransaction);
                org.springframework.transaction.support.TransactionSynchronizationManager.setCurrentTransactionReadOnly(false);
                OptionBReceiptRepository.requireWriteTransaction();check(true,"serializable write transaction marker accepted");
            }finally{org.springframework.transaction.support.TransactionSynchronizationManager.clear();}
            System.out.println("TOTAL="+passed+" PASS; synthetic SDK request/response only; NO S3, PostgreSQL or production operations");
        }finally{Files.deleteIfExists(file);}
    }
}
