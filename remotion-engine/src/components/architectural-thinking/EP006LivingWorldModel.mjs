import {collectWorldPorts,resolvePortRoute,sampleTransit} from './ATPremiumBehaviorV1.mjs';

const freeze = value => {
 if(value && typeof value === 'object' && !Object.isFrozen(value)){
  Object.values(value).forEach(freeze);
  Object.freeze(value);
 }
 return value;
};
export const ZONES = freeze([
 {id:'human',position:[-6,2,0]},
 {id:'intelligence',position:[2.85,2,0]},
 {id:'commerce',position:[6,2,0]},
 {id:'control',position:[6,-2.5,0]},
 {id:'payment',position:[12,2,0]},
 {id:'audit',position:[6,-5,0]}
]);
export const NODES = freeze([
 {id:'phone',position:[-6,2,0],ports:[{id:'intent',position:[1.16,-.55,.44]}]},
 {id:'intent',position:[-1.8,1.65,.12],ports:[{id:'input',position:[-1.53,0,.55]},{id:'output',position:[1.53,0,.55]}]},
 {id:'agent',position:[2.85,2,0],ports:[{id:'input',position:[-2.03,-.35,.67]},{id:'commerce',position:[2.03,.72,.67]},{id:'authority',position:[2.03,-.35,.67]}]}
]);
export const CONTROL_BOUNDARY = freeze({id:'boundary',position:[6.65,1.65,.12],ports:[{id:'input',position:[-.52,0,.55]}]});
export const SHOT01_BODIES=freeze({phone:[2.85,4.9,1.45],intent:[3.35,3.0,1.45],agent:[4.4,4.05,2.4],boundary:[1.25,2.7,1.5]});
export const WORLD_PORTS = freeze(collectWorldPorts([...NODES,CONTROL_BOUNDARY]));
export const ROUTES = freeze({
 extraction:{from:'phone.intent',to:'intent.input'},
 submission:{from:'intent.output',to:'agent.input'},
 potential:{from:'agent.authority',to:'boundary.input'}
});
export const PURCHASE_INTENT = freeze({origin:'New York',destination:'London',departure:'Next Friday',quantity:1,maxMinorUnits:50000,currency:'USD',feesIncluded:true});
export const HYPOTHETICAL_OFFER = freeze({totalMinorUnits:60000,currency:'USD',hypothetical:true});
export const SHOT01_ANCHORS = freeze({
 open:'Imagine opening an AI assistant',
 intent:'Find me a flight from New York',
 destination:'London',
 departure:'next Friday',
 budget:'five hundred dollars',
 fees:'including all fees',
 booking:'If you find a suitable flight, book it.',
 confirm:'You confirm the instruction',
 close:'close the app',
 higherQuestion:'But what happens if the AI finds a better flight',
 higherPrice:'six hundred dollars',
 limitQuestion:'What actually stops it from spending more than you allowed?',
 followMoney:'To answer that question, we need to follow the money.'
});
export function validateShot01Clock(cues,durationInFrames){
 if(!Number.isSafeInteger(durationInFrames)||durationInFrames<2||!cues||typeof cues!=='object')throw Error('INVALID_SHOT01_CLOCK');
 const keys=Object.keys(SHOT01_ANCHORS);
 if(Object.keys(cues).length!==keys.length)throw Error('SHOT01_CUES_MUST_BE_EXACT');
 let previous=-1;
 for(const key of keys){
  const frame=cues[key];
  if(!Object.prototype.hasOwnProperty.call(cues,key)||!Number.isSafeInteger(frame)||frame<=previous||frame>=durationInFrames)throw Error('MISSING_OR_UNORDERED_SHOT01_CUE:'+key);
  previous=frame;
 }
 return true;
}
export function shot01State(frame,cues,durationInFrames){
 validateShot01Clock(cues,durationInFrames);
 if(!Number.isSafeInteger(frame)||frame<0||frame>=durationInFrames)throw Error('FRAME_OUTSIDE_SHOT01');
 const confirmed=frame>=cues.confirm;
 const closed=frame>=cues.close;
 const extraction=frame>=cues.intent&&frame<=cues.confirm;
 const revealIntent=frame>=cues.intent;
 const agentVisible=confirmed;
 const route=resolvePortRoute(WORLD_PORTS,ROUTES.submission);
 const transit=sampleTransit(route,frame,cues.confirm,cues.close);
 return {
  frame,phoneState:closed?'CLOSED':confirmed?'CONFIRMED':'EDITING',
  intentVisible:revealIntent,budgetVisible:frame>=cues.budget,
  agentVisible,agentProcessing:closed,
  extractionVisible:extraction,
  extractionTransit:extraction?sampleTransit(resolvePortRoute(WORLD_PORTS,ROUTES.extraction),frame,cues.intent,cues.confirm):null,
  submissionVisible:confirmed,submissionTransit:transit,
  higherOfferVisible:frame>=cues.higherPrice&&frame<cues.followMoney,
  boundaryVisible:frame>=cues.higherQuestion&&frame<cues.followMoney+42,
  limitQuestionVisible:frame>=cues.limitQuestion,
  focus:frame>=cues.followMoney?'AGENT_HANDOFF':frame>=cues.higherQuestion?'CONTROL_BOUNDARY':closed?'AGENT':confirmed?'SUBMISSION':revealIntent?'INTENT':'PHONE',
  paymentExecuted:false,ticketIssued:false,mandateCreated:false,
  intent:PURCHASE_INTENT,hypotheticalOffer:frame>=cues.higherPrice&&frame<cues.followMoney?HYPOTHETICAL_OFFER:null
 };
}

const ease=t=>{const x=Math.max(0,Math.min(1,t));return x*x*(3-2*x);};
// A matched edit uses the same world and active data state, not a second topology.
export function shot01AgentCloseup(frame,cues){
 return frame>=cues.close+24 && frame<cues.higherQuestion-36;
}
export function shot01CameraPose(frame,cues,durationInFrames){
 validateShot01Clock(cues,durationInFrames);
 if(!Number.isSafeInteger(frame)||frame<0||frame>=durationInFrames)throw Error('FRAME_OUTSIDE_SHOT01');
 const poses=[
  {at:0,values:[-3.55,2.08,185]},
  {at:cues.intent,values:[-3.65,2.0,163]},
  {at:Math.max(cues.booking,cues.confirm-30),values:[-1.85,2,119]},
  {at:Math.max(cues.close,cues.higherQuestion-30),values:[.05,2.08,109]},
  {at:cues.followMoney+42,values:[-1.65,2,119]}
 ];
 let result=poses[0].values;
 for(let i=1;i<poses.length;i++){
  const p=poses[i];if(frame<p.at)break;
  const next=poses[i+1]?.at??durationInFrames;
  const span=i===2?Math.max(1,cues.confirm-p.at):i===3?Math.max(1,cues.higherQuestion-p.at):Math.max(1,Math.min(24,next-p.at));
  const r=ease((frame-p.at)/span);
  result=result.map((x,j)=>x+(p.values[j]-x)*r);
  if(r<1)break;
 }
 if(shot01AgentCloseup(frame,cues)){
  const elapsed=frame-cues.close-24;
  const drift=ease(elapsed/Math.max(1,cues.higherQuestion-cues.close-60));
  result=[.60+.12*drift,2.0,170+7*drift];
 }
 return {target:[result[0],result[1],0],position:[result[0]+4.9,result[1]+3.2,22],zoom:result[2]};
}
export function shot01FieldTransits(cues){
 return ['intent','destination','departure','budget','fees','booking'].map(key=>({id:'intent-field-'+key,kind:'document',startFrame:cues[key],endFrame:Math.min(cues.confirm,cues[key]+22),scale:.48})).filter(t=>t.endFrame>t.startFrame);
}
