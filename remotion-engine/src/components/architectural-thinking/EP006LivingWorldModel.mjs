import {collectWorldPorts,resolvePortRoute,sampleTransit,sampleRoute} from './ATPremiumBehaviorV1.mjs';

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
  boundaryVisible:frame>=cues.higherQuestion&&frame<shot01HandoffFrame(cues,durationInFrames),
  limitQuestionVisible:frame>=cues.limitQuestion,
  focus:frame>=cues.followMoney?'AGENT_HANDOFF':frame>=cues.higherQuestion?'CONTROL_BOUNDARY':closed?'AGENT':confirmed?'SUBMISSION':revealIntent?'INTENT':'PHONE',
  paymentExecuted:false,ticketIssued:false,mandateCreated:false,
  intent:PURCHASE_INTENT,hypotheticalOffer:frame>=cues.higherPrice&&frame<cues.followMoney?HYPOTHETICAL_OFFER:null
 };
}

const ease=t=>{const x=Math.max(0,Math.min(1,t));return x*x*(3-2*x);};
export function shot01HandoffFrame(cues,duration){
 return Math.max(cues.followMoney,Math.min(cues.followMoney+42,duration-24));
}
export function shot01AgentCloseup(frame,cues){
 return frame>=cues.close+24 && frame<cues.higherQuestion;
}
export function shot01View(frame,cues,durationInFrames){
 validateShot01Clock(cues,durationInFrames);
 if(!Number.isSafeInteger(frame)||frame<0||frame>=durationInFrames)throw Error('FRAME_OUTSIDE_SHOT01');
 const phase=frame<cues.confirm?'REQUEST':frame>=shot01HandoffFrame(cues,durationInFrames)?'HANDOFF':frame>=cues.higherQuestion?'RISK':shot01AgentCloseup(frame,cues)?'PROCESS':'TRANSFER';
 const drift=ease((frame-(phase==='REQUEST'?0:phase==='PROCESS'?cues.close+24:phase==='RISK'?cues.higherQuestion:phase==='HANDOFF'?shot01HandoffFrame(cues,durationInFrames):cues.confirm))/90);
 const [x,y,zoom,dx,dy]=phase==='REQUEST'?[-3.6,2.12,174+4*drift,2.4,1.3]:
 phase==='PROCESS'?[.6,2.05,162+4*drift,4.9,3.2]:
 phase==='RISK'?[6.65,2.05,137+3*drift,4.9,3.2]:
 [-1.6,2.0,119+3*drift,4.9,3.2];
 const bodyIds=phase==='REQUEST'?['phone']:phase==='PROCESS'?['intent','agent']:phase==='RISK'?['agent','boundary']:['phone','intent','agent'];
 const panel=phase==='REQUEST'?{id:'request-panel',left:1080,right:1832,top:136,bottom:938}:phase==='RISK'?{id:'risk-panel',left:1140,right:1832,top:145,bottom:942}:null;
 const heading=panel?null:{id:'heading',left:88,right:1832,top:55,bottom:145};
 const caption=phase==='TRANSFER'||phase==='HANDOFF'?{id:'caption',left:100,right:1820,top:950,bottom:1020}:null;
 return {phase,bodyIds,panel,heading,caption,camera:{target:[x,y,0],position:[x+dx,y+dy,22],zoom}};
}
export function shot01CameraPose(frame,cues,durationInFrames){
 return shot01View(frame,cues,durationInFrames).camera;
}
export function shot01FieldTransits(cues){
 return ['intent','destination','departure','budget','fees','booking'].map(key=>({id:'intent-field-'+key,kind:'document',startFrame:cues[key],endFrame:Math.min(cues.confirm,cues[key]+22),scale:.48})).filter(t=>t.endFrame>t.startFrame);
}

export function shot01SignalSamples(points,frame,startFrame,endFrame){
 const head=sampleTransit(points,frame,startFrame,endFrame);
 if(!head)return [];
 const p=(frame-startFrame)/(endFrame-startFrame);
 const trail=Array.from({length:5},(_,i)=>({progress:p-(i+1)*.027,opacity:.58-i*.095,scale:1-(i+1)*.12})).filter(t=>t.progress>=0);
 return [{position:head.position,opacity:1,scale:1,head:true},...trail.map(t=>({...t,position:sampleRoute(points,t.progress).position,head:false}))];
}

export function shot01DecisionModel(frame,cues){
 const fields=[
  {id:'origin',key:'Origin',value:'New York',cue:'intent'},
  {id:'destination',key:'Destination',value:'London',cue:'destination'},
  {id:'date',key:'Departure',value:'Next Friday',cue:'departure'},
  {id:'budget',key:'Max total',value:'USD 500',cue:'budget'},
  {id:'fees',key:'Fees',value:'Included',cue:'fees'},
  {id:'action',key:'Action',value:'Book if suitable',cue:'booking'}
 ].map(field=>({...field,revealed:frame>=cues[field.cue]}));
 const arrived=frame>=cues.close;
 const span=Math.max(1,cues.higherQuestion-cues.close);
 const p=Math.max(0,Math.min(1,(frame-cues.close)/span));
 const stage=frame<cues.confirm?'WAIT':!arrived?'RECEIVE':p<.24?'PLAN':p<.53?'SEARCH':p<.77?'COMPARE':'EVALUATE';
 return {fields,stage,arrived,confirmed:frame>=cues.confirm,limitMinorUnits:PURCHASE_INTENT.maxMinorUnits,
  offeredMinorUnits:frame>=cues.higherPrice&&frame<cues.followMoney?HYPOTHETICAL_OFFER.totalMinorUnits:null,
  policyOutcome:null,bookingExecuted:false,paymentExecuted:false};
}
export function shot01ExtractionCurve(from,to){
 const dx=to[0]-from[0],dy=to[1]-from[1];
 if(dx<=0||!from.every(Number.isFinite)||!to.every(Number.isFinite))throw Error('INVALID_EXTRACTION_BRIDGE');
 return [from,[from[0]+dx*.38,from[1]],[to[0]-dx*.32,to[1]],to];
}
export function shot01BezierPoint(points,p){
 const q=Math.max(0,Math.min(1,p)),r=1-q;
 return [0,1].map(i=>r*r*r*points[0][i]+3*r*r*q*points[1][i]+3*r*q*q*points[2][i]+q*q*q*points[3][i]);
}
