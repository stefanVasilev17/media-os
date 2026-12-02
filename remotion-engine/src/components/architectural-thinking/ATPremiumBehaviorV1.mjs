// Pure visual simulation only; never use as a real authorization or payment engine.
function requireValue(ok,message){if(!ok)throw new Error(message);}

function finiteNumber(v){return typeof v==="number"&&Number.isFinite(v);}

function validScalar(v){return v===null||typeof v==="string"||typeof v==="boolean"||finiteNumber(v);}

export function evaluateChecks(rules,inputs){
 requireValue(Array.isArray(rules)&&rules.length>0&&inputs&&typeof inputs==="object"&&!Array.isArray(inputs),"INVALID_CHECK_INPUT");
 const seen=new Set();
 const checks=rules.map(rule=>{
  requireValue(rule&&typeof rule.id==="string"&&rule.id.trim()&&typeof rule.field==="string"&&rule.field.trim()&&!seen.has(rule.id),"INVALID_RULE_ID");
  seen.add(rule.id);
  const own=Object.prototype.hasOwnProperty.call(inputs,rule.field);
  const value=own?inputs[rule.field]:undefined;
  const expected=rule.expected;
  let pass=false;
  switch(rule.op){
   case "eq":requireValue(validScalar(expected),"INVALID_EXPECTED");pass=own&&validScalar(value)&&value===expected;break;
   case "lte":case "gte":case "lt":case "gt":
    requireValue(finiteNumber(expected),"INVALID_EXPECTED");
    pass=own&&finiteNumber(value)&&(rule.op==="lte"?value<=expected:rule.op==="gte"?value>=expected:rule.op==="lt"?value<expected:value>expected);break;
   case "oneOf":requireValue(Array.isArray(expected)&&expected.length>0&&expected.every(validScalar),"INVALID_EXPECTED");pass=own&&validScalar(value)&&expected.includes(value);break;
   case "true":pass=own&&value===true;break;
   default:throw new Error("UNSUPPORTED_CHECK_OPERATOR");
  }
  return {id:rule.id,field:rule.field,passed:pass,reason:pass?"PASS":own?"RULE_FAILED":"MISSING_INPUT"};
 });
 return {allowed:checks.every(x=>x.passed),checks};
}

export function sampleVerification(rules,inputs,progress){
 requireValue(finiteNumber(progress)&&progress>=0&&progress<=1,"INVALID_PROGRESS");
 const evaluated=evaluateChecks(rules,inputs),count=rules.length,position=progress*count;
 const checks=evaluated.checks.map((c,i)=>({...c,state:progress===1||position>=i+1?(c.passed?"PASS":"FAIL"):position>=i?"ACTIVE":"QUIET"}));
 const complete=progress===1;
 return {checks,complete,outcome:complete?(evaluated.allowed?"ALLOWED":"REJECTED"):"PENDING"};
}

export function routeSegments(points){
 requireValue(Array.isArray(points)&&points.length>=2&&points.every(p=>Array.isArray(p)&&p.length===3&&p.every(finiteNumber)),"INVALID_ROUTE");
 return points.slice(1).map((to,i)=>{const from=points[i],length=Math.hypot(...to.map((v,j)=>v-from[j]));requireValue(length>0&&finiteNumber(length),"ZERO_OR_INVALID_SEGMENT");return {from:[...from],to:[...to],length};});
}

export function sampleRoute(points,progress){
 requireValue(finiteNumber(progress)&&progress>=0&&progress<=1,"INVALID_PROGRESS");
 const segments=routeSegments(points),total=segments.reduce((n,s)=>n+s.length,0);
 requireValue(finiteNumber(total),"INVALID_ROUTE_LENGTH");
 let remaining=total*progress;
 for(let i=0;i<segments.length;i++){const s=segments[i];if(remaining<=s.length||i===segments.length-1){const t=Math.min(1,remaining/s.length);return {position:s.from.map((v,j)=>v+(s.to[j]-v)*t),segment:i,progress};}remaining-=s.length;}
 throw new Error("UNREACHABLE_ROUTE");
}

export function sampleTransit(points,frame,startFrame,endFrame){
 requireValue([frame,startFrame,endFrame].every(Number.isSafeInteger)&&startFrame>=0&&endFrame>startFrame,"INVALID_TRANSIT_FRAMES");
 routeSegments(points);
 if(frame<startFrame||frame>endFrame)return null;
 return sampleRoute(points,(frame-startFrame)/(endFrame-startFrame));
}

export function operationLookup(records,request,now){
 requireValue(Array.isArray(records)&&request&&typeof request.key==="string"&&request.key.trim()&&typeof request.fingerprint==="string"&&request.fingerprint.trim()&&Number.isSafeInteger(now)&&now>=0,"INVALID_OPERATION");
 const ids=new Set();
 for(const r of records){requireValue(r&&typeof r.key==="string"&&r.key.trim()&&!ids.has(r.key)&&typeof r.fingerprint==="string"&&r.fingerprint.trim()&&Number.isSafeInteger(r.expiresAt)&&r.expiresAt>=0&&["PENDING","AUTHORIZED","CAPTURED","DECLINED","UNKNOWN"].includes(r.state),"INVALID_OPERATION_RECORD");ids.add(r.key);}
 const match=records.find(r=>r.key===request.key);
 if(!match)return {decision:"NEW",record:null};
 if(match.fingerprint!==request.fingerprint)return {decision:"CONFLICT",record:{...match}};
 if(now>=match.expiresAt)return {decision:"EXPIRED_RECONCILE",record:{...match}};
 if(match.state==="PENDING"||match.state==="UNKNOWN")return {decision:"RECONCILE",record:{...match}};
 return {decision:"REUSE",record:{...match}};
}

export function projectEvents(events,frame,correlationId){
 requireValue(Array.isArray(events)&&Number.isSafeInteger(frame)&&frame>=0,"INVALID_EVENT_TIMELINE");
 const ids=new Set();for(const e of events){requireValue(e&&typeof e.id==="string"&&e.id.trim()&&!ids.has(e.id)&&Number.isSafeInteger(e.frame)&&e.frame>=0&&typeof e.correlationId==="string"&&e.correlationId.trim()&&typeof e.kind==="string"&&e.kind.trim(),"INVALID_EVENT");ids.add(e.id);}
 return events.filter(e=>e.frame<=frame&&(correlationId===undefined||e.correlationId===correlationId)).map(e=>({...e})).sort((a,b)=>a.frame-b.frame||(a.id<b.id?-1:a.id>b.id?1:0));
}

export function checkProjectedBounds(bounds,width,height,margin=24){
 requireValue(Array.isArray(bounds)&&finiteNumber(width)&&finiteNumber(height)&&finiteNumber(margin)&&margin>=0&&width>2*margin&&height>2*margin,"INVALID_VIEWPORT");
 const ids=new Set();const violations=[];
 for(const b of bounds){
  requireValue(b&&typeof b.id==="string"&&b.id.trim()&&!ids.has(b.id)&&[b.left,b.top,b.right,b.bottom].every(finiteNumber)&&b.right>=b.left&&b.bottom>=b.top,"INVALID_PROJECTED_BOUNDS");ids.add(b.id);
  if(b.left<margin||b.top<margin||b.right>width-margin||b.bottom>height-margin)violations.push(b.id);
 }
 return {fits:violations.length===0,violations};
}

export function checkLabelClearance(labels,bodies){
 requireValue(Array.isArray(labels)&&Array.isArray(bodies),"INVALID_CLEARANCE");
 const valid=r=>r&&typeof r.id==="string"&&r.id.trim()&&[r.left,r.top,r.right,r.bottom].every(finiteNumber)&&r.right>=r.left&&r.bottom>=r.top;
 requireValue(labels.every(valid)&&bodies.every(valid),"INVALID_CLEARANCE_BOUNDS");
 const overlaps=(a,b)=>a.left<b.right&&a.right>b.left&&a.top<b.bottom&&a.bottom>b.top;
 const collisions=[];
 labels.forEach((a,i)=>{for(const b of bodies){if(a.ownerId!==b.id&&overlaps(a,b))collisions.push([a.id,b.id]);}for(const b of labels.slice(i+1)){if(overlaps(a,b))collisions.push([a.id,b.id]);}});
 return {clear:collisions.length===0,collisions};
}

export function sampleStateTimeline(initial,transitions,events,frame){
 if(typeof initial!=="string"||!initial.trim()||!Array.isArray(transitions)||!Array.isArray(events)||!Number.isSafeInteger(frame)||frame<0)throw Error("INVALID_STATE_TIMELINE");
 const graph=new Map();
 for(const t of transitions){
  if(!t||![t.from,t.event,t.to].every(v=>typeof v==="string"&&v.trim()))throw Error("INVALID_STATE_TRANSITION");
  const key=JSON.stringify([t.from,t.event]);if(graph.has(key))throw Error("AMBIGUOUS_STATE_TRANSITION");
  graph.set(key,t.to);
 }
 const ids=new Set(),positions=new Set();
 for(const e of events){
  if(!e||typeof e.id!=="string"||!e.id.trim()||ids.has(e.id)||typeof e.type!=="string"||!e.type.trim()||!Number.isSafeInteger(e.frame)||e.frame<0||!Number.isSafeInteger(e.order)||e.order<0)throw Error("INVALID_STATE_EVENT");
  const position=JSON.stringify([e.frame,e.order]);if(positions.has(position))throw Error("AMBIGUOUS_STATE_EVENT_ORDER");
  ids.add(e.id);positions.add(position);
 }
 let state=initial;const applied=[];
 for(const e of events.filter(e=>e.frame<=frame).sort((a,b)=>a.frame-b.frame||a.order-b.order)){
  const next=graph.get(JSON.stringify([state,e.type]));if(next===undefined)throw Error("ILLEGAL_STATE_TRANSITION");
  state=next;applied.push(e.id);
 }
 return {state,applied};
}

export function collectWorldPorts(nodes){
 if(!Array.isArray(nodes))throw Error("INVALID_NODES");
 const nodeIds=new Set(),result=[];
 const coord=v=>Array.isArray(v)&&v.length===3&&v.every(n=>typeof n==="number"&&Number.isFinite(n));
 const validId=v=>typeof v==="string"&&/^[A-Za-z][A-Za-z0-9_-]*$/.test(v);
 for(const node of nodes){
  if(!node||!validId(node.id)||nodeIds.has(node.id)||!coord(node.position)||!Array.isArray(node.ports))throw Error("INVALID_NODE");
  nodeIds.add(node.id);
  const localIds=new Set();
  for(const port of node.ports){
   if(!port||!validId(port.id)||localIds.has(port.id)||!coord(port.position))throw Error("INVALID_NODE_PORT");
   localIds.add(port.id);
   const position=node.position.map((v,i)=>v+port.position[i]);
   if(!coord(position))throw Error("INVALID_WORLD_PORT");
   result.push({id:node.id+"."+port.id,position});
  }
 }
 return result;
}

export function resolvePortRoute(ports,route){
 if(!Array.isArray(ports)||!route||typeof route.from!=="string"||typeof route.to!=="string"||route.from===route.to||!Array.isArray(route.via??[]))throw Error("INVALID_PORT_ROUTE");
 const indexed=new Map();
 for(const p of ports){
  if(!p||typeof p.id!=="string"||!p.id.trim()||indexed.has(p.id)||!Array.isArray(p.position)||p.position.length!==3||!p.position.every(n=>typeof n==="number"&&Number.isFinite(n)))throw Error("INVALID_WORLD_PORT");
  indexed.set(p.id,p.position);
 }
 const from=indexed.get(route.from),to=indexed.get(route.to);
 if(!from||!to)throw Error("UNKNOWN_ROUTE_PORT");
 const points=[from,...(route.via??[]),to].map(p=>{
  if(!Array.isArray(p)||p.length!==3||!p.every(n=>typeof n==="number"&&Number.isFinite(n)))throw Error("INVALID_ROUTE_POINT");
  return [...p];
 });
 for(let i=1;i<points.length;i++){
  const length=Math.hypot(...points[i].map((v,j)=>v-points[i-1][j]));
  if(!Number.isFinite(length)||length===0)throw Error("ZERO_OR_INVALID_SEGMENT");
 }
 return points;
}
