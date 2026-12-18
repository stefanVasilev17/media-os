package com.architecturalthinking.mediaos.control;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Standalone, fixed-template worker. No arbitrary commands, source or repository access. */
public final class ControlJavaWorker {
    private ControlJavaWorker(){}
    public static ControlExecutionService.Result run(ControlExecutionService.Lease lease,Path root)throws Exception{
        if(!ControlFixture.BASE_SHA.equals(lease.baseSha()))throw new IllegalArgumentException("Unrecognized fixture base");
        String source=ControlFixture.source(lease.lower(),lease.upper());
        Path dir=Files.createTempDirectory(root,"control-code-");
        Files.writeString(dir.resolve("Clamp.java"),source,StandardOpenOption.CREATE_NEW);
        Files.writeString(dir.resolve("ClampTest.java"),ControlFixture.tests(lease.lower(),lease.upper()),StandardOpenOption.CREATE_NEW);
        Files.createDirectory(dir.resolve("classes"));
        Path jdk=Path.of(System.getProperty("java.home"),"bin");
        int compile=execute(dir,List.of(jdk.resolve("javac").toString(),"-proc:none","-d","classes","Clamp.java","ClampTest.java"),"compile.txt");
        int test=compile==0?execute(dir,List.of(jdk.resolve("java").toString(),"-Xmx64m","-cp","classes","ClampTest"),"test.txt"):-1;
        String output=read(dir.resolve(compile==0?"test.txt":"compile.txt"));
        return new ControlExecutionService.Result(lease.leaseId(),lease.baseSha(),source,ControlFixture.sha(source),compile,test,output);
    }
    private static int execute(Path dir,List<String> args,String output)throws Exception{
        ProcessBuilder pb=new ProcessBuilder(args).directory(dir.toFile()).redirectErrorStream(true).redirectOutput(dir.resolve(output).toFile());
        pb.environment().clear();
        Process p=pb.start();
        try{if(!p.waitFor(30,TimeUnit.SECONDS)){p.destroyForcibly();p.waitFor();return 124;}return p.exitValue();}
        finally{if(p.isAlive())p.destroyForcibly();}
    }
    private static String read(Path file)throws Exception{
        try(var in=Files.newInputStream(file)){return new String(in.readNBytes(3900),java.nio.charset.StandardCharsets.UTF_8);}
    }
    public static void main(String[] args)throws Exception{
        URI origin=URI.create(required("MEDIAOS_CONTROL_WORKER_URL"));
        if(origin.getUserInfo()!=null||origin.getFragment()!=null||origin.getQuery()!=null||origin.getHost()==null||
                !(origin.getPath().isEmpty()||origin.getPath().equals("/"))||
                !("https".equals(origin.getScheme())||("http".equals(origin.getScheme())&&Set.of("127.0.0.1","localhost").contains(origin.getHost()))))
            throw new IllegalArgumentException("Invalid worker origin");
        String id=required("MEDIAOS_CONTROL_WORKER_ID"),token=required("MEDIAOS_CONTROL_WORKER_TOKEN");
        Path root=Path.of(required("MEDIAOS_CONTROL_WORKER_DIR")).toRealPath();
        var client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NEVER).build();
        var mapper=new ObjectMapper();
        var claim=post(client,origin.resolve("/api/v1/worker/control-code/claim"),id,token,"{}");
        if(claim.statusCode()==204)return;
        if(claim.statusCode()!=200)throw new IllegalStateException("Claim rejected");
        var lease=mapper.readValue(claim.body(),ControlExecutionService.Lease.class);
        var result=run(lease,root);
        var response=post(client,origin.resolve("/api/v1/worker/control-code/"+lease.id()+"/complete"),id,token,mapper.writeValueAsString(result));
        if(response.statusCode()!=200)throw new IllegalStateException("Completion not confirmed; do not retry automatically");
    }
    private static HttpResponse<String> post(HttpClient client,URI uri,String id,String token,String body)throws Exception{
        return client.send(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(20)).header("Content-Type","application/json")
                .header("X-Worker-Id",id).header("X-MediaOS-Workload-Token",token).POST(HttpRequest.BodyPublishers.ofString(body)).build(),HttpResponse.BodyHandlers.ofString());
    }
    private static String required(String key){String v=System.getenv(key);if(v==null||v.isBlank())throw new IllegalStateException("Missing worker configuration: "+key);return v;}
}
