import type {V3,PortNode,WorldPort,PortRoute} from './ATPremiumBehaviorV1.mjs';
export const ZONES: readonly {id:string;position:V3}[];
export const NODES: PortNode[];
export const CONTROL_BOUNDARY: PortNode;
export const SHOT01_BODIES:Readonly<Record<'phone'|'intent'|'agent'|'boundary',V3>>;
export const WORLD_PORTS: WorldPort[];
export const ROUTES: {extraction:PortRoute;submission:PortRoute;potential:PortRoute};
export const PURCHASE_INTENT: Readonly<{origin:string;destination:string;departure:string;quantity:number;maxMinorUnits:number;currency:string;feesIncluded:boolean}>;
export const HYPOTHETICAL_OFFER: Readonly<{totalMinorUnits:number;currency:string;hypothetical:true}>;
export const SHOT01_ANCHORS: Readonly<Record<'open'|'intent'|'destination'|'departure'|'budget'|'fees'|'booking'|'confirm'|'close'|'higherQuestion'|'higherPrice'|'limitQuestion'|'followMoney',string>>;
export type Shot01Cues=Record<keyof typeof SHOT01_ANCHORS,number>;
type Transit={position:V3;segment:number;progress:number}|null;
export type Shot01State={frame:number;phoneState:'EDITING'|'CONFIRMED'|'CLOSED';intentVisible:boolean;budgetVisible:boolean;agentVisible:boolean;agentProcessing:boolean;extractionVisible:boolean;extractionTransit:Transit;submissionVisible:boolean;submissionTransit:Transit;higherOfferVisible:boolean;boundaryVisible:boolean;limitQuestionVisible:boolean;focus:'PHONE'|'INTENT'|'SUBMISSION'|'AGENT'|'CONTROL_BOUNDARY'|'AGENT_HANDOFF';paymentExecuted:false;ticketIssued:false;mandateCreated:false;intent:typeof PURCHASE_INTENT;hypotheticalOffer:typeof HYPOTHETICAL_OFFER|null};
export function validateShot01Clock(cues:Shot01Cues,durationInFrames:number):true;
export function shot01State(frame:number,cues:Shot01Cues,durationInFrames:number):Shot01State;

export function shot01CameraPose(frame:number,cues:Shot01Cues,durationInFrames:number):{target:V3;position:V3;zoom:number};

export function shot01FieldTransits(cues:Shot01Cues):{id:string;kind:'document';startFrame:number;endFrame:number;scale:number}[];

export function shot01AgentCloseup(frame:number,cues:Shot01Cues):boolean;

export type Shot01View={phase:'REQUEST'|'TRANSFER'|'PROCESS'|'RISK'|'HANDOFF';bodyIds:('phone'|'intent'|'agent'|'boundary')[];panel:import('./ATPremiumBehaviorV1.mjs').Bounds|null;heading:import('./ATPremiumBehaviorV1.mjs').Bounds|null;caption:import('./ATPremiumBehaviorV1.mjs').Bounds|null;camera:ReturnType<typeof shot01CameraPose>};
export function shot01View(frame:number,cues:Shot01Cues,durationInFrames:number):Shot01View;
export function shot01HandoffFrame(cues:Shot01Cues,durationInFrames:number):number;

export function shot01SignalSamples(points:V3[],frame:number,startFrame:number,endFrame:number):{position:V3;opacity:number;scale:number;head:boolean}[];

export type Shot01DecisionStage='WAIT'|'RECEIVE'|'PLAN'|'SEARCH'|'COMPARE'|'EVALUATE';
export function shot01DecisionModel(frame:number,cues:Shot01Cues):{fields:{id:string;key:string;value:string;cue:keyof Shot01Cues;revealed:boolean}[];stage:Shot01DecisionStage;arrived:boolean;confirmed:boolean;limitMinorUnits:number;offeredMinorUnits:number|null;policyOutcome:null;bookingExecuted:false;paymentExecuted:false};
export function shot01ExtractionCurve(from:readonly [number,number],to:readonly [number,number]):number[][];
export function shot01BezierPoint(points:number[][],p:number):number[];
