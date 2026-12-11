package com.architecturalthinking.mediaos.workflow;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import java.io.IOException;
import java.util.UUID;
import static com.architecturalthinking.mediaos.workflow.OptionBPublication.*;

/** Uses only the separately proposed append-only schema, never creates tables at runtime.
 * All insert methods must execute inside the same transaction as the fenced READY transition. */
final class OptionBReceiptRepository {
    record Stored<T>(T value,String sha256){}
    record ReelReceipt(UUID packageId,UUID filmId,UUID reelId,UUID auditId,String masterReceiptSha256,DerivativeData derivative){}
    record VerticalReceipt(UUID packageId,UUID filmId,UUID reelId,UUID auditId,String masterReceiptSha256,String reelReceiptSha256,VerticalData vertical){}
    private record Raw(String json,String hash){}
    private final JdbcClient jdbc;private final ObjectMapper mapper;
    OptionBReceiptRepository(JdbcClient jdbc,ObjectMapper mapper){this.jdbc=jdbc;this.mapper=mapper;}
    boolean schemaReady(){return jdbc.sql("select to_regclass('episode_scene_plan_option_b_master') is not null and to_regclass('episode_scene_plan_option_b_derivative') is not null").query(Boolean.class).single();}
    private String encode(Object value){try{String raw=mapper.writeValueAsString(value);check(raw.getBytes(java.nio.charset.StandardCharsets.UTF_8).length<=131072,"OPTION_B_RECEIPT_TOO_LARGE");return raw;}catch(IOException ex){throw new IllegalStateException("OPTION_B_RECEIPT_ENCODING_FAILED",ex);}}
    private <T> Stored<T> decode(Raw raw,Class<T> cls){try{check(raw!=null&&raw.hash().equals(digest(raw.json())),"OPTION_B_RECEIPT_HASH_DRIFT");T value=mapper.readerFor(cls).with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).with(JsonParser.Feature.STRICT_DUPLICATE_DETECTION).readValue(raw.json());check(raw.json().equals(encode(value)),"OPTION_B_RECEIPT_NONCANONICAL");return new Stored<>(value,raw.hash());}catch(IOException ex){throw new IllegalStateException("OPTION_B_RECEIPT_DECODING_FAILED",ex);}}
    static void requireWriteTransaction(){
        var isolation=org.springframework.transaction.support.TransactionSynchronizationManager.getCurrentTransactionIsolationLevel();
        check(org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive()
                &&!org.springframework.transaction.support.TransactionSynchronizationManager.isCurrentTransactionReadOnly()
                &&Integer.valueOf(java.sql.Connection.TRANSACTION_SERIALIZABLE).equals(isolation),"OPTION_B_RECEIPT_REQUIRES_SERIALIZABLE_WRITE_TRANSACTION");
    }
    Stored<Pair> insertMaster(Pair pair){requireWriteTransaction();var c=pair.canonical().blob();var p=pair.playback().blob();c.requirePinned();p.requirePinned();String json=encode(pair),hash=digest(json);
        check(jdbc.sql("""
            insert into episode_scene_plan_option_b_master(package_id,film_id,admission_sha256,receipt_sha256,canonical_key,canonical_sha256,canonical_bytes,playback_sha256,playback_bytes,payload_json)
            values(:pkg,:film,:admission,:receipt,:key,:canonical,:cbytes,:playback,:pbytes,:json)
            """).param("pkg",pair.packageId()).param("film",pair.filmId()).param("admission",pair.admissionSha256()).param("receipt",hash).param("key",c.key()).param("canonical",c.sha256()).param("cbytes",c.bytes()).param("playback",p.sha256()).param("pbytes",p.bytes()).param("json",json).update()==1,"OPTION_B_MASTER_INSERT_FAILED");return new Stored<>(pair,hash);}
    Stored<Pair> master(UUID pkg,UUID film){return jdbc.sql("""
        select payload_json,receipt_sha256,admission_sha256,canonical_key,canonical_sha256,canonical_bytes,playback_sha256,playback_bytes
        from episode_scene_plan_option_b_master where package_id=:pkg and film_id=:film
        """).param("pkg",pkg).param("film",film).query((r,n)->{var stored=decode(new Raw(r.getString(1),r.getString(2)),Pair.class);var p=stored.value();var c=p.canonical().blob();var b=p.playback().blob();c.requirePinned();b.requirePinned();check(pkg.equals(p.packageId())&&film.equals(p.filmId())&&p.admissionSha256().equals(r.getString(3))&&c.key().equals(r.getString(4))&&c.sha256().equals(r.getString(5))&&c.bytes()==r.getLong(6)&&b.sha256().equals(r.getString(7))&&b.bytes()==r.getLong(8),"OPTION_B_MASTER_ROW_DRIFT");return stored;}).optional().orElseThrow(()->new IllegalStateException("OPTION_B_MASTER_RECEIPT_MISSING"));}
    void insertReel(ReelReceipt r){insertDerivative(r.packageId(),r.filmId(),r.reelId(),r.auditId(),r.masterReceiptSha256(),null,"REEL",r.derivative().blob(),r);}
    void insertVertical(VerticalReceipt v){insertDerivative(v.packageId(),v.filmId(),v.reelId(),v.auditId(),v.masterReceiptSha256(),v.reelReceiptSha256(),"VERTICAL",v.vertical().blob(),v);}
    private void insertDerivative(UUID pkg,UUID film,UUID reel,UUID audit,String master,String parent,String kind,Blob b,Object value){requireWriteTransaction();b.requirePinned();String json=encode(value);check(jdbc.sql("""
        insert into episode_scene_plan_option_b_derivative(package_id,film_id,reel_id,kind,audit_id,master_receipt_sha256,parent_reel_receipt_sha256,receipt_sha256,object_key,sha256,byte_count,payload_json)
        values(:pkg,:film,:reel,:kind,:audit,:master,:parent,:receipt,:key,:sha,:bytes,:json)
        """).param("pkg",pkg).param("film",film).param("reel",reel).param("kind",kind).param("audit",audit).param("master",master).param("parent",parent,java.sql.Types.VARCHAR).param("receipt",digest(json)).param("key",b.key()).param("sha",b.sha256()).param("bytes",b.bytes()).param("json",json).update()==1,"OPTION_B_DERIVATIVE_INSERT_FAILED");}
    Stored<ReelReceipt> reel(UUID pkg,UUID film,UUID reel,String master){return derivative(pkg,film,reel,master,"REEL",ReelReceipt.class);}
    Stored<VerticalReceipt> vertical(UUID pkg,UUID film,UUID reel,String master){return derivative(pkg,film,reel,master,"VERTICAL",VerticalReceipt.class);}
    private <T> Stored<T> derivative(UUID pkg,UUID film,UUID reel,String master,String kind,Class<T> cls){return jdbc.sql("""
        select payload_json,receipt_sha256,audit_id,parent_reel_receipt_sha256,object_key,sha256,byte_count
        from episode_scene_plan_option_b_derivative where package_id=:pkg and film_id=:film and reel_id=:reel and master_receipt_sha256=:master and kind=:kind
        """).param("pkg",pkg).param("film",film).param("reel",reel).param("master",master).param("kind",kind).query((rs,n)->{
            var stored=decode(new Raw(rs.getString(1),rs.getString(2)),cls);Object value=stored.value();Blob b;
            if(value instanceof ReelReceipt r){check(pkg.equals(r.packageId())&&film.equals(r.filmId())&&reel.equals(r.reelId())&&master.equals(r.masterReceiptSha256())&&r.auditId().equals(rs.getObject(3,UUID.class))&&rs.getString(4)==null,"OPTION_B_REEL_ROW_DRIFT");b=r.derivative().blob();}
            else if(value instanceof VerticalReceipt v){check(pkg.equals(v.packageId())&&film.equals(v.filmId())&&reel.equals(v.reelId())&&master.equals(v.masterReceiptSha256())&&v.auditId().equals(rs.getObject(3,UUID.class))&&v.reelReceiptSha256().equals(rs.getString(4)),"OPTION_B_VERTICAL_ROW_DRIFT");b=v.vertical().blob();}
            else throw new IllegalStateException("OPTION_B_DERIVATIVE_TYPE_INVALID");
            b.requirePinned();check(b.key().equals(rs.getString(5))&&b.sha256().equals(rs.getString(6))&&b.bytes()==rs.getLong(7),"OPTION_B_DERIVATIVE_OBJECT_DRIFT");return stored;
        }).optional().orElseThrow(()->new IllegalStateException("OPTION_B_DERIVATIVE_RECEIPT_MISSING"));}
}
