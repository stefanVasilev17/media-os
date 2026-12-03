import {collectWorldPorts,resolvePortRoute,sampleTransit} from '../../components/architectural-thinking/ATPremiumBehaviorV1.mjs';

const freeze = value => {
 if(value && typeof value === 'object' && !Object.isFrozen(value)){
  Object.values(value).forEach(freeze);
  Object.freeze(value);
 }
 return value;
};
export const ZONES = freeze([
 {id:'human',position:[-6,2,0]},
 {id:'intelligence',position:[0,2,0]},
 {id:'commerce',position:[6,2,0]},
 {id:'control',position:[6,-2.5,0]},
 {id:'payment',position:[12,2,0]},
 {id:'audit',position:[6,-5,0]}
]);
export const NODES = freeze([
 {id:'phone',position:[-6,2,0],ports:[{id:'intent',position:[1.08,-.85,.23]}]},
 {id:'intent',position:[-3,1.15,.23],ports:[{id:'input',position:[-.84,0,0]},{id:'output',position:[.84,0,0]}]},
 {id:'agent',position:[0,2,0],ports:[{id:'input',position:[-1.8,-.85,.23]},{id:'commerce',position:[1.8,.65,.23]},{id:'authority',position:[1.8,-.65,.23]}]}
]);
export const WORLD_PORTS = freeze(collectWorldPorts(NODES));
export const ROUTES = freeze({
 extraction:{from:'phone.intent',to:'intent.input'},
 submission:{from:'intent.output',to:'agent.input'}
});
export const PURCHASE_INTENT = freeze({origin:'New York',destination:'London',departure:'Next Friday',quantity:1,maxMinorUnits:50000,currency:'USD',feesIncluded:true});
export const HYPOTHETICAL_OFFER = freeze({totalMinorUnits:60000,currency:'USD',hypothetical:true});
export const SHOT01_ANCHORS = freeze({
 open:'Imagine opening an AI assistant',
 intent:'Find me a flight from New York to London next Friday',
 budget:'five hundred dollars',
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
  higherOfferVisible:frame>=cues.higherPrice,
  limitQuestionVisible:frame>=cues.limitQuestion,
  focus:frame>=cues.followMoney?'AGENT_HANDOFF':frame>=cues.higherQuestion?'CONTROL_BOUNDARY':closed?'AGENT':confirmed?'SUBMISSION':revealIntent?'INTENT':'PHONE',
  paymentExecuted:false,ticketIssued:false,mandateCreated:false,
  intent:PURCHASE_INTENT,hypotheticalOffer:frame>=cues.higherPrice?HYPOTHETICAL_OFFER:null
 };
}
