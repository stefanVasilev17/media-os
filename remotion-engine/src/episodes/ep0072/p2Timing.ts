import type {P2VisualState} from './P2World';
export const EP0072_SHOT01_COMPOSITION = 'EP0072-SHOT01-P2-V4-VISUAL';
export const P2_SOURCE_SHA = 'acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b';
export const P2_NARRATION_SHA = '1e6c9a07697991271b12dc824acdb6857413ad0853f43440ed6fecf5a1ff8029';
export const P2_VISUAL_SHA = '358213ec1fa422e5481456a3c964ee853225492945dacf24c62ac6de70e4886f';
export const P2_PACKAGE_ID = '9dac04aa-6177-4a24-8f82-3b76d9242c68';
export const IDS = ['SHOT01-B01','SHOT01-B02','SHOT01-B03','SHOT01-B04','SHOT01-B05','SHOT01-B06','SHOT01-B07','SHOT01-B08'] as const;
export type P2RenderProps = {episodeKey:string;shotKey:string;packageId:string;durationInFrames:number;sourceSha256:string;narrationSha256:string;visualSha256:string;voiceTakeId:string;audioSha256:string;expectedSourceCommit:string;directorCpuApproved:boolean;previewOnly:boolean;cueFrames:Record<string,number>};
export function requireP2RenderProps(p:P2RenderProps,frames:number,fps:number):number[] {
 if(!p||p.episodeKey!=='EP0072'||p.shotKey!=='SHOT01'||p.packageId!==P2_PACKAGE_ID||p.sourceSha256!==P2_SOURCE_SHA||p.narrationSha256!==P2_NARRATION_SHA||p.visualSha256!==P2_VISUAL_SHA||p.directorCpuApproved!==true||p.previewOnly!==false||!(/^[a-f0-9]{40}$/.test(p.expectedSourceCommit))||!(/^[a-f0-9]{64}$/.test(p.audioSha256))||!(/^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$/.test(p.voiceTakeId))||fps!==30||!Number.isInteger(frames)||frames<600||frames>9000||frames!==p.durationInFrames||!p.cueFrames||Object.keys(p.cueFrames).length!==IDS.length)throw Error('EP0072_P2_IDENTITY_OR_RENDER_PROPS_INVALID');
 const cues=IDS.map(id=>p.cueFrames[id]);
 if(cues.some((n,i)=>!Number.isInteger(n)||n<0||n>=frames||(i>0&&n<=cues[i-1]))||frames-cues[7]<2)throw Error('EP0072_P2_REAL_CUE_FRAMES_INVALID');
 return cues;
}
export function p2StateAt(frame:number,cues:readonly number[]):P2VisualState {
 if(!Number.isInteger(frame)||frame<0||cues.length!==8||cues.some((n,i)=>!Number.isInteger(n)||n<0||(i>0&&n<=cues[i-1])))throw Error('EP0072_P2_FRAME_INVALID');
 const [,card,collapse,recovery,approved,,,follow]=cues;
 const progress=Math.max(0,Math.min(1,(frame-card)/Math.max(1,Math.min(12,collapse-card))));
 const eased=progress*progress*(3-2*progress);
 return {terminal:frame>=approved?'APPROVED':frame>=card?'PROCESSING':'READY',cardProgress:eased,hypothetical:frame>=collapse,recovery:frame>=recovery,contactless:frame>=card,downstream:frame>=follow};
}

/** Presentation only: all event positions are derived from verified provider cues. */
export type P2Presentation = Readonly<{
 coffeeOpacity:number;
 cameraY:number;
 cameraScale:number;
}>;
const P2_CLOSE_SCALE=1.035;
const P2_RSA_FOCUS_Y=12;
const P2_MAX_TRANSITION_FRAMES=12;
function easedBetween(frame:number,start:number,end:number):number {
 const t=Math.max(0,Math.min(1,(frame-start)/Math.max(1,Math.min(P2_MAX_TRANSITION_FRAMES,end-start))));
 return t*t*(3-2*t);
}
export function p2PresentationAt(frame:number,cues:readonly number[],durationInFrames:number):P2Presentation {
 // Validate the same semantic timeline and fail closed on invalid frame bounds.
 p2StateAt(frame,cues);
 if(!Number.isInteger(durationInFrames)||durationInFrames<600||durationInFrames>9000||frame>=durationInFrames||durationInFrames-cues[7]<2)throw Error('EP0072_P2_PRESENTATION_BOUNDS_INVALID');
 const [coffee,card,collapse,recovery,,,,follow]=cues;
 const coffeeOpacity=easedBetween(frame,coffee,card);
 const rsaFocus=easedBetween(frame,collapse,recovery);
 const widen=easedBetween(frame,follow,durationInFrames-1);
 return {coffeeOpacity,cameraY:P2_RSA_FOCUS_Y*rsaFocus*(1-widen),cameraScale:1+(P2_CLOSE_SCALE-1)*(1-widen)};
}
