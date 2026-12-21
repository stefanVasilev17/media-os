import test from 'node:test';
import * as model from './src/components/architectural-thinking/ATPremiumBehaviorV1.mjs';
function regressionCases(m){
 const eq=(a,b)=>{if(JSON.stringify(a)!==JSON.stringify(b))throw Error("Expected "+JSON.stringify(b)+" got "+JSON.stringify(a));};
 const throws=(f)=>{let hit=false;try{f();}catch{hit=true;}if(!hit)throw Error("Expected rejection");};
 const rules=[{id:"signature",field:"signatureValid",op:"true"},{id:"scope",field:"currency",op:"eq",expected:"USD"},{id:"limit",field:"amountMinor",op:"lte",expected:50000}];
 const input={signatureValid:true,currency:"USD",amountMinor:48000};
 const path=[[0,0,0],[3,0,0],[3,4,0]];
 const record={key:"OP-1",fingerprint:"merchant-B:48000:USD",state:"AUTHORIZED",expiresAt:100};
 const req={key:record.key,fingerprint:record.fingerprint};
 const rect=(id,left,top,right,bottom)=>({id,left,top,right,bottom});
 return [
 ["policy allows valid request",()=>eq(m.evaluateChecks(rules,input).allowed,true)],
 ["policy denies 550 dollars",()=>eq(m.evaluateChecks(rules,{...input,amountMinor:55000}).allowed,false)],
 ["policy includes exact limit",()=>eq(m.evaluateChecks(rules,{...input,amountMinor:50000}).allowed,true)],
 ["missing and mistyped inputs fail closed",()=>{eq(m.evaluateChecks(rules,{currency:"USD",amountMinor:48000}).checks[0].reason,"MISSING_INPUT");eq(m.evaluateChecks(rules,{...input,amountMinor:"48000"}).allowed,false);}],
 ["other operators support non-payment domains",()=>eq(m.evaluateChecks([{id:"age",field:"age",op:"lt",expected:60},{id:"type",field:"type",op:"oneOf",expected:["READ","LIST"]}],{age:10,type:"READ"}).allowed,true)],
 ["unsupported and duplicate rules rejected",()=>{throws(()=>m.evaluateChecks([{id:"x",field:"a",op:"bad"}],{}));throws(()=>m.evaluateChecks([rules[0],rules[0]],input));}],
 ["decision withheld until all checks complete",()=>{eq(m.sampleVerification(rules,input,0).checks.map(x=>x.state),["ACTIVE","QUIET","QUIET"]);eq(m.sampleVerification(rules,input,.9).outcome,"PENDING");eq(m.sampleVerification(rules,input,1).outcome,"ALLOWED");eq(m.sampleVerification(rules,{...input,amountMinor:55000},1).outcome,"REJECTED");}],
 ["determinism and immutable input",()=>{const before=JSON.stringify(input);eq(m.sampleVerification(rules,input,.5),m.sampleVerification(rules,input,.5));eq(JSON.stringify(input),before);}],
 ["arc length and exact endpoints on 3D path",()=>{eq(m.sampleRoute(path,0).position,[0,0,0]);eq(m.sampleRoute(path,1).position,[3,4,0]);eq(m.sampleRoute(path,0.5).position,[3,.5,0]);}],
 ["reverse route and inactive frames",()=>{eq(m.sampleTransit([...path].reverse(),10,10,20).position,[3,4,0]);eq(m.sampleTransit(path,9,10,20),null);eq(m.sampleTransit(path,21,10,20),null);}],
 ["invalid route and progress rejected",()=>{throws(()=>m.sampleRoute([[0,0,0],[0,0,0]],.5));throws(()=>m.sampleRoute(path,1.1));}],
 ["existing operation reused and no mutation",()=>{eq(m.operationLookup([record],req,50).decision,"REUSE");eq(m.operationLookup([record],req,50).record,record);}],
 ["different payload, expiry and unknown fail safely",()=>{eq(m.operationLookup([record],{...req,fingerprint:"different"},50).decision,"CONFLICT");eq(m.operationLookup([record],req,100).decision,"EXPIRED_RECONCILE");eq(m.operationLookup([{...record,state:"UNKNOWN"}],req,50).decision,"RECONCILE");eq(m.operationLookup([] ,req,50).decision,"NEW");}],
 ["duplicate operation keys rejected",()=>throws(()=>m.operationLookup([record,record],req,50))],
 ["event chronology, filtering and deterministic tie-break",()=>{const events=[{id:"b",frame:3,kind:"B",correlationId:"x"},{id:"a",frame:3,kind:"A",correlationId:"x"},{id:"c",frame:9,kind:"C",correlationId:"x"},{id:"d",frame:1,kind:"D",correlationId:"y"}];eq(m.projectEvents(events,3,"x").map(e=>e.id),["a","b"]);throws(()=>m.projectEvents([events[0],events[0]],3));}],
 ["projected viewport edge clipping is detected",()=>{eq(m.checkProjectedBounds([rect("good",24,24,1896,1056)],1920,1080).fits,true);eq(m.checkProjectedBounds([rect("cut",24,24,1930,1056)],1920,1080).violations,["cut"]);}],
 ["label collision detected without blocking own body",()=>{eq(m.checkLabelClearance([{...rect("label",30,30,70,50),ownerId:"own"}],[rect("own",20,20,90,90)]).clear,true);eq(m.checkLabelClearance([rect("label",30,30,70,50)],[rect("other",60,40,90,90)]).clear,false);}]
 ];
}
for(const [name,run] of regressionCases(model))test(name,run);

const stateCases=()=>{
 const graph=[{from:"CREATED",event:"SEND",to:"PENDING"},{from:"PENDING",event:"TIMEOUT",to:"UNKNOWN"},{from:"UNKNOWN",event:"RECONCILE",to:"AUTHORIZED"},{from:"AUTHORIZED",event:"CAPTURE",to:"CAPTURED"}];
 const ev=[{id:"s",type:"SEND",frame:3,order:0},{id:"t",type:"TIMEOUT",frame:7,order:0},{id:"r",type:"RECONCILE",frame:10,order:0},{id:"c",type:"CAPTURE",frame:14,order:0}];
 const assert=(a,b)=>{if(JSON.stringify(a)!==JSON.stringify(b))throw Error("STATE_TEST_FAILED");};const rejects=fn=>{let rejected=false;try{fn()}catch{rejected=true}if(!rejected)throw Error("EXPECTED_STATE_REJECTION");};
 return [
 ["timeline preserves unknown without misrepresenting failure",()=>{assert(model.sampleStateTimeline("CREATED",graph,ev,6).state,"PENDING");assert(model.sampleStateTimeline("CREATED",graph,ev,7).state,"UNKNOWN");assert(model.sampleStateTimeline("CREATED",graph,ev,12).state,"AUTHORIZED");}],
 ["capture cannot occur before authorization",()=>rejects(()=>model.sampleStateTimeline("CREATED",graph,[ev[3]],14))],
 ["frame event order is explicit and deterministic",()=>{const same=[{...ev[1],frame:3,order:1},ev[0]];assert(model.sampleStateTimeline("CREATED",graph,same,3),{state:"UNKNOWN",applied:["s","t"]});rejects(()=>model.sampleStateTimeline("CREATED",graph,[{...same[0],order:0},ev[0]],3));}],
 ["timeline does not mutate events or apply future state",()=>{const b=JSON.stringify(ev);assert(model.sampleStateTimeline("CREATED",graph,ev,0),{state:"CREATED",applied:[]});assert(model.sampleStateTimeline("CREATED",graph,ev,14).state,"CAPTURED");assert(JSON.stringify(ev),b);}]
 ];
};
for(const [name,run] of stateCases())test(name,run);

const portCases=(model)=>{
 const a={id:"agent",position:[-2,1,0],ports:[{id:"out",position:[1,0,0]}]};
 const b={id:"policy",position:[3,1,0],ports:[{id:"in",position:[-1,0,0]}]};
 const eq=(x,y)=>{if(JSON.stringify(x)!==JSON.stringify(y))throw Error("PORT_ASSERTION_FAILED");};
 const rejects=f=>{let hit=false;try{f()}catch{hit=true}if(!hit)throw Error("EXPECTED_PORT_REJECTION");};
 return [
 ["world ports follow stable translated node geometry",()=>eq(model.collectWorldPorts([a,b]),[{id:"agent.out",position:[-1,1,0]},{id:"policy.in",position:[2,1,0]}])],
 ["port route uses exact from/to coordinates",()=>eq(model.resolvePortRoute(model.collectWorldPorts([a,b]),{from:"agent.out",to:"policy.in",via:[[0,1,0],[0,2,0],[2,2,0]]}),[[-1,1,0],[0,1,0],[0,2,0],[2,2,0],[2,1,0]])],
 ["missing, duplicate or zero-length ports fail closed",()=>{rejects(()=>model.collectWorldPorts([a,a]));rejects(()=>model.resolvePortRoute(model.collectWorldPorts([a,b]),{from:"agent.out",to:"missing.in"}));rejects(()=>model.resolvePortRoute(model.collectWorldPorts([a,b]),{from:"agent.out",to:"policy.in",via:[[-1,1,0]]}));}]
 ];
};
for(const [name,run] of portCases(model))test(name,run);
