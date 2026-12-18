import {MODEL_IDS,type ModelId,type Vec} from './geometry.ts';
export const ASSET_CATALOG={
 'enterprise-server@4':['Enterprise Server','compute','stacked processing blades',['ENTERPRISE_SERVER','COMPUTE_SERVER','SERVER'],[[-.84,0,0],[.84,0,0]]],
 'network-gateway@4':['Network Gateway','routing','open entry checkpoint',['NETWORK_GATEWAY','GATEWAY'],[[0,-.15,1.5],[0,-.15,-1.4]]],
 'traffic-router@4':['Traffic Router','routing','one route selected',['TRAFFIC_ROUTER','ROUTER'],[[-1.24,.08,0],[.98,.08,-.77],[.98,.08,0],[.98,.08,.77]]],
 'database@1':['Database','data','persistent records',['DATABASE','SQL_DATABASE','POSTGRESQL','USER_DATABASE'],[[-.94,0,0],[.94,0,0]]],
 'memory-cache@1':['Memory Cache','data','fast memory lookup',['CACHE','REDIS','MEMORY_CACHE'],[[-1.21,0,0],[1.21,0,0]]],
 'message-broker@1':['Message Broker','async','queued messages',['MESSAGE_BROKER','KAFKA','QUEUE','EVENT_BROKER'],[[-1.25,0,0],[1.25,0,0]]],
 'object-storage@1':['Object Storage','data','stored objects',['OBJECT_STORAGE','S3','BLOB_STORAGE'],[[-1.11,0,0],[1.11,0,0]]],
 'dns-resolver@1':['DNS Resolver','network','name lookup',['DNS','DNS_RESOLVER'],[[-1.36,.12,0],[1.4,.12,0]]],
 'network-firewall@1':['Firewall','security','traffic policy',['FIREWALL','NETWORK_FIREWALL'],[[-1.1,0,0],[1.1,0,0]]],
 'rate-limiter@1':['Rate Limiter','resilience','admission threshold',['RATE_LIMITER','THROTTLE'],[[-1.28,-.62,.44],[1.28,-.62,.44]]],
 'circuit-breaker@1':['Circuit Breaker','resilience','open or closed path',['CIRCUIT_BREAKER'],[[-1.2,.08,0],[1.2,.08,0]]],
 'scheduler@1':['Scheduler','async','scheduled jobs',['SCHEDULER','JOB_SCHEDULER'],[[-1.37,.2,0],[1.17,.2,0]]],
 'identity-provider@1':['Identity Provider','security','identity assertion',['IDENTITY_PROVIDER','IDP'],[[-1.1,0,0],[1.1,0,0]]],
 'credential-vault@1':['Credential Vault','security','protected credentials',['CREDENTIAL_VAULT','SECRET_STORE'],[[-.95,0,0],[.95,0,0]]],
 'payment-terminal@1':['Payment Terminal','payments','payment initiation',['PAYMENT_TERMINAL','POS_TERMINAL'],[[-.71,0,0],[.71,0,0]]],
 'payment-card@1':['Payment Card','payments','card credential',['PAYMENT_CARD','BANK_CARD'],[]],
 'bank-issuer@1':['Issuer Bank','payments','issuer authorization',['ISSUER_BANK','BANK_ISSUER'],[[-1.24,0,0],[1.24,0,0]]],
 'transaction-ledger@1':['Transaction Ledger','payments','ordered ledger entries',['TRANSACTION_LEDGER','LEDGER'],[[-1.11,0,0],[1.11,0,0]]],
 'risk-engine@1':['Risk Engine','security','inspect risk signals',['RISK_ENGINE','FRAUD_ENGINE'],[[-1.2,0,0],[1.56,0,0]]],
 'monitoring-dashboard@1':['Monitoring','observability','metric history',['MONITORING','METRICS_DASHBOARD'],[[-1.28,.2,0]]],
 'container-orchestrator@1':['Container Orchestrator','compute','workload placement',['CONTAINER_ORCHESTRATOR','KUBERNETES'],[[-1.3,-.25,0],[1.3,-.25,0]]]
} satisfies Record<ModelId,[string,string,string,string[],Vec[]]>;
export const CANDIDATE_STATUS='NATIVE_REVIEW_CANDIDATE' as const;
export type CatalogStatus='DIRECTOR_LOCKED_REUSE_ONLY'|'EXISTING_REQUIRES_DIRECTOR_REVIEW'|typeof CANDIDATE_STATUS;
export type LibraryEntry={assetId:string;aliases:readonly string[];status:CatalogStatus;sourcePath:string;version?:string;gitBlobSha?:string;capabilities?:readonly string[]};
export const candidates:LibraryEntry[]=MODEL_IDS.map(id=>({assetId:id,aliases:ASSET_CATALOG[id][3],status:CANDIDATE_STATUS,sourcePath:'remotion-engine/src/cinematic-v4/Asset.tsx',version:id.split('@')[1],capabilities:['3D_GEOMETRY','FRAME_STATE','PORT_ANCHORS']}));
export const existingV3:LibraryEntry[]=[
 ['enterprise-server@3','ENTERPRISE_SERVER','COMPUTE_SERVER','SERVER'],
 ['network-gateway@3','NETWORK_GATEWAY','GATEWAY'],
 ['traffic-router@3','TRAFFIC_ROUTER','ROUTER'],
 ['client-laptop@3','CLIENT_LAPTOP','LAPTOP','CLIENT_DEVICE'],
 ['mail-service@3','MAIL_SERVICE','EMAIL_SERVICE']
].map(([assetId,...aliases])=>({assetId,aliases,status:'EXISTING_REQUIRES_DIRECTOR_REVIEW',sourcePath:'remotion-engine/src/cinematic-v3/PremiumAssets.tsx',version:'3',capabilities:['3D_GEOMETRY','FRAME_STATE']}));
const key=(s:string)=>s.trim().toUpperCase().replace(/[\s-]+/g,'_');
/** A candidate never becomes production-approved just because it matches an alias. */
export function resolveLibrary(query:string,approved:readonly LibraryEntry[],review:readonly LibraryEntry[],required:readonly string[]=[]){
 const q=key(query);
 if(!q)throw new Error('Empty asset request');
 if(!approved.length||!review.length)throw new Error('Trusted legacy and premium catalogs must both be loaded before asset planning');
 const matching=(list:readonly LibraryEntry[])=>list.filter(e=>[e.assetId,...e.aliases].map(key).includes(q));
 const compatible=(e:LibraryEntry)=>required.every(c=>(e.capabilities??[]).includes(c));
 const locked=matching(approved).filter(e=>e.status==='DIRECTOR_LOCKED_REUSE_ONLY'&&compatible(e));
 if(locked.length===1)return {decision:'REUSE_APPROVED' as const,asset:locked[0]};
 if(locked.length>1)return {decision:'REVIEW_AMBIGUITY' as const,matches:locked};
 const all=[...matching(approved),...matching(review),...matching(existingV3),...matching(candidates)];
 const unique=[...new Map(all.map(e=>[e.assetId,e])).values()];
 if(unique.length)return {decision:'REVIEW_EXISTING' as const,matches:unique};
 return {decision:'MISSING_PROPOSE_NEW' as const,matches:[]};
}
export function localPorts(id:ModelId){return ASSET_CATALOG[id][4].map((p,i)=>({id:i===0?'in':'out-'+i,position:[...p] as Vec}));}
