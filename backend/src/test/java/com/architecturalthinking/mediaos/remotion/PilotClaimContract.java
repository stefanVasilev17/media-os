package com.architecturalthinking.mediaos.remotion;
import java.util.*;import java.sql.*;import com.fasterxml.jackson.databind.ObjectMapper;
public class PilotClaimContract{
 static int n;static void pass(boolean b,String s){if(!b)throw new AssertionError(s);System.out.println("PASS "+(++n)+" "+s);}
 static final String R="00000000-0000-4000-8000-000000000008";
 static final ObjectMapper M=new ObjectMapper();
 static Map<String,Object> props(){var p=new LinkedHashMap<String,Object>();p.put("scope","ADMITTED_SCENE_PLAN_V1");p.put("packageId",Ep008PilotClaimPolicy.PACKAGE);p.put("episodeKey","EP008");p.put("shotKey","SHOT01");p.put("sourceSha256",Ep008PilotClaimPolicy.SOURCE);p.put("selectedPrototypeSha256",Ep008PilotClaimPolicy.P3);p.put("candidatePrototypeSha256s",List.of("f0a8743decae85d69d2ab168757bd9aa788c1afe7711360ff2e8d848e026c20e","8d5de90cd22910231f9c5097f55b718379a3c7ee63998aa84eedaa5a5d8e3eb8",Ep008PilotClaimPolicy.P3));return p;}
 static int check(Connection c,Map<String,Object> p,boolean other,String id)throws Exception{
 String sql="with remotion_render as (select cast(? as uuid) id, '11111111-1111-1111-1111-111111111111'::uuid project_id,'QUEUED' status,'AT-FACTORY-SCENE-PLAN' composition_id,cast(? as jsonb) input_props"+(other?" union all select '00000000-0000-4000-8000-000000000009'::uuid,'11111111-1111-1111-1111-111111111111'::uuid,'QUEUED','OTHER','{}'::jsonb":"")+") select count(*) from remotion_render where status='QUEUED' "+Ep008PilotClaimPolicy.predicate(R);
 try(var s=c.prepareStatement(sql)){s.setString(1,id);s.setString(2,M.writeValueAsString(p));try(var r=s.executeQuery()){r.next();return r.getInt(1);}}
 }
 static void set(Object x,String k,Object v)throws Exception{var f=x.getClass().getDeclaredField(k);f.setAccessible(true);f.set(x,v);}
 public static void main(String[]a)throws Exception{
 var controller=new RemotionCpuWorkerController(null,M,null,"fixture-key");
 try{controller.claim("wrong",Ep008PilotClaimPolicy.WORKER,"a".repeat(40),Ep008PilotClaimPolicy.TARGET);throw new AssertionError("auth");}catch(org.springframework.web.server.ResponseStatusException e){pass(e.getStatusCode().value()==401,"actual controller worker auth first");}
 pass(controller.claim("fixture-key",Ep008PilotClaimPolicy.WORKER,"a".repeat(40),Ep008PilotClaimPolicy.TARGET).getStatusCode().value()==204,"actual controller reserved worker default closed");
 set(controller,"localPilotBridge",true);set(controller,"localPilotRenderId",R);
 pass(controller.claim("fixture-key",Ep008PilotClaimPolicy.WORKER,"a".repeat(40),Ep008PilotClaimPolicy.TARGET).getStatusCode().value()==204,"actual controller release gate closed");
 set(controller,"scenePlanExecutionEnabled",true);set(controller,"scenePlanNativeCommit","a".repeat(40));set(controller,"scenePlanReleaseCommit","a".repeat(40));
 try{controller.claim("fixture-key",Ep008PilotClaimPolicy.WORKER,"a".repeat(40),Ep008PilotClaimPolicy.TARGET);throw new AssertionError("tx");}catch(IllegalStateException e){pass("PILOT_TRANSACTION_REQUIRED".equals(e.getMessage()),"actual controller requires transaction");}
 pass(!Ep008PilotClaimPolicy.permits(false,Ep008PilotClaimPolicy.WORKER,Ep008PilotClaimPolicy.TARGET,R),"reserved worker denied default");
 pass(Ep008PilotClaimPolicy.permits(false,"legacy", "",null),"legacy unchanged default");
 pass(!Ep008PilotClaimPolicy.permits(true,"legacy",Ep008PilotClaimPolicy.TARGET,R),"wrong worker denied");
 pass(!Ep008PilotClaimPolicy.permits(true,Ep008PilotClaimPolicy.WORKER,"",R),"generic scope denied");
 pass(!Ep008PilotClaimPolicy.permits(true,Ep008PilotClaimPolicy.WORKER,Ep008PilotClaimPolicy.TARGET,""),"missing render denied");
 pass(Ep008PilotClaimPolicy.permits(true,Ep008PilotClaimPolicy.WORKER,Ep008PilotClaimPolicy.TARGET,R),"exact config contract");
 try(var c=DriverManager.getConnection("jdbc:postgresql://127.0.0.1:55483/postgres","media_os","")){c.setReadOnly(true);
 pass(check(c,props(),false,R)==1,"actual PG predicate + existing imported EP008");
 for(var ep:List.of("EP001","EP002","EP003","EP004","EP005","EP006","EP007","EP009","EP900")){var p=props();p.put("episodeKey",ep);pass(check(c,p,false,R)==0,"deny "+ep);}
 for(var k:List.of("scope","packageId","shotKey","sourceSha256","selectedPrototypeSha256","candidatePrototypeSha256s")){var p=props();p.put(k,"wrong");pass(check(c,p,false,R)==0,"deny "+k);}
 var p=props();p.put("candidatePrototypeSha256s",List.of("f0a8743decae85d69d2ab168757bd9aa788c1afe7711360ff2e8d848e026c20e","8d5de90cd22910231f9c5097f55b718379a3c7ee63998aa84eedaa5a5d8e3eb8",Ep008PilotClaimPolicy.P3,Ep008PilotClaimPolicy.P3));pass(check(c,p,false,R)==0,"duplicate candidate denied");
 pass(check(c,props(),true,R)==0,"other queued work denied");pass(check(c,props(),false,"00000000-0000-4000-8000-000000000009")==0,"wrong render denied");
 }System.out.println("TOTAL="+n+" READ_ONLY_SQL_AND_POLICY_CONTRACT");
 }
}
