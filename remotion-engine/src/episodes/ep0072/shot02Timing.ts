// EP0072 SHOT02 C03 — distinct private Director review contract.
export const COMPOSITION='EP0072-SHOT02-P1-C03-V1-VISUAL';
export const PACKAGE='9dac04aa-6177-4a24-8f82-3b76d9242c68';
export const SOURCE='acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b';
export const NARRATION='f7fd6205809fff6f0d598ec4a9e09db6ddf0a9564c8dd49dfffb7c96ab135664';
export const VISUAL='P1-C03-V1';
export const PREVIOUS_RENDER='f8faf0a9-3eac-42ea-9e2d-72b4c6d414b4';
export const PREVIOUS_COMMIT='8c17ae141f970610c1299475aab00ca82458b91e';
export const IDS=['SHOT02-B01','SHOT02-B02','SHOT02-B03','SHOT02-B04','SHOT02-B05','SHOT02-B06','SHOT02-B07','SHOT02-B08'] as const;
export const DETAIL=['account','terminal','provider','acquiring','network','issuer','decision','connect','failure','questions','genuine','allow','declined','settlement','later','chip','rsa'] as const;
export type DetailKey=typeof DETAIL[number];
export type Props={episodeKey:string;shotKey:string;packageId:string;durationInFrames:number;sourceSha256:string;narrationSha256:string;visualContract:string;voiceTakeId:string;audioSha256:string;expectedSourceCommit:string;directorCpuApproved:boolean;previewOnly:boolean;renderPurpose:string;cueFrames:Record<string,number>;detailFrames:Record<string,number>;previousRenderId:string;previousSourceCommit:string;previousVideoSha256:string;previousFrameCount:number;previousLastEncodedFrame:number;previousLastFrameDataUri:string};
export type Timeline={duration:number;cueFrames:Record<string,number>;detailFrames:Record<string,number>};
export const clamp=(n:number)=>Math.max(0,Math.min(1,n));
export const smooth=(n:number)=>{const a=clamp(n);return a*a*(3-2*a)};
export const between=(f:number,a:number,b:number)=>smooth((f-a)/Math.max(1,b-a));
function ordered(keys:readonly string[],map:Record<string,number>,frames:number){
 return !!map&&Object.keys(map).length===keys.length&&keys.every((k,i)=>Number.isInteger(map[k])&&map[k]>=0&&map[k]<frames&&(i===0||map[k]>map[keys[i-1]]));
}
export function requireTimeline(c:Record<string,number>,d:Record<string,number>,frames:number):Timeline{
 if(!Number.isInteger(frames)||frames<600||frames>9000||!ordered(IDS,c,frames)||!ordered(DETAIL,d,frames)||
    d.account<c[IDS[0]]||d.provider!==c[IDS[1]]||d.acquiring<c[IDS[2]]||d.issuer>=d.decision||
    d.decision!==c[IDS[3]]||d.questions>c[IDS[4]]||d.genuine<c[IDS[4]]||d.declined!==c[IDS[5]]||
    d.settlement!==c[IDS[6]]||d.chip<c[IDS[7]]||d.rsa>=frames||frames-c[IDS[7]]<30||
    d.settlement-d.declined<60||d.chip-d.settlement<60||d.declined-d.allow<24)
    throw Error('EP0072_SHOT02_INVALID_PROVIDER_TIMELINE_OR_READABILITY');
 return {duration:frames,cueFrames:c,detailFrames:d};
}
export function requireProps(p:Props,frames:number,fps:number,width:number,height:number){
 if(!p||p.episodeKey!=='EP0072'||p.shotKey!=='SHOT02'||p.packageId!==PACKAGE||p.sourceSha256!==SOURCE||p.narrationSha256!==NARRATION||p.visualContract!==VISUAL||p.directorCpuApproved!==true||p.previewOnly!==false||p.renderPurpose!=='DIRECTOR_REVIEW'||!(/^[a-f0-9]{40}$/.test(p.expectedSourceCommit))||!(/^[a-f0-9]{64}$/.test(p.audioSha256))||!(/^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$/.test(p.voiceTakeId))||fps!==30||width!==1920||height!==1080||frames!==p.durationInFrames||p.previousRenderId!==PREVIOUS_RENDER||p.previousSourceCommit!==PREVIOUS_COMMIT||!(/^[a-f0-9]{64}$/.test(p.previousVideoSha256))||p.previousFrameCount!==929||p.previousLastEncodedFrame!==928||!(/^data:image\/png;base64,[A-Za-z0-9+/=]+$/.test(p.previousLastFrameDataUri))||p.previousLastFrameDataUri.length>12000032)
  throw Error('EP0072_SHOT02_PRIVATE_PREDECESSOR_OR_PROPS_INVALID');
 return requireTimeline(p.cueFrames,p.detailFrames,frames);
}
export function shot02State(frame:number,t:Timeline){
 if(!Number.isInteger(frame)||frame<0||frame>=t.duration)throw Error('EP0072_SHOT02_FRAME_INVALID');
 const d=t.detailFrames,c=t.cueFrames;
 const reveal=(at:number,end=t.duration,n=18)=>between(frame,at,Math.min(at+n,Math.max(at+1,end-1)));
 const opening=between(frame,0,Math.min(30,Math.max(12,d.account)));
 const widen=between(frame,d.account,d.provider);
 const routeStart=[d.terminal,d.acquiring,d.network,d.issuer],routeEnd=[d.provider,d.network,d.issuer,d.decision];
 const compare=reveal(d.questions,d.declined),settle=reveal(d.settlement,d.chip),macro=reveal(d.chip,t.duration,48);
 const comparison=frame>=d.questions&&frame<d.settlement;
 const settlement=frame>=d.settlement&&frame<d.chip;
 const focus=frame>=d.chip?'chip':frame>=d.settlement?'settlement':frame>=d.declined?'declined':frame>=d.questions?'questions':frame>=d.failure?'boundary':frame>=d.decision?'decision':frame>=d.acquiring?'route':frame>=d.terminal?'provider':frame>=d.account?'account':'opening';
 const responseEnd=Math.min(d.questions,Math.max(d.decision+1,d.connect));
 return {opening,widen,compare,settle,macro,comparison,settlement,focus,
  labels:[frame>=d.account,frame>=d.provider,frame>=d.acquiring,frame>=d.network,frame>=d.issuer],
  nodeReveal:[1,1,reveal(d.acquiring,d.network),reveal(d.network,d.issuer),reveal(d.issuer,d.decision)],
  request:routeStart.map((v,i)=>between(frame,v,routeEnd[i])),
  response:Array.from({length:4},(_,i)=>between(frame,d.decision+(responseEnd-d.decision)*(3-i)/4,d.decision+(responseEnd-d.decision)*(4-i)/4)),
  decision:frame>=d.decision,genuine:frame>=d.genuine,allow:frame>=d.allow,declined:frame>=d.declined&&frame<d.settlement,rsa:frame>=d.rsa,
  predecessorOpacity:1-between(frame,0,Math.min(16,Math.max(1,d.account))),
  compact:between(frame,d.questions,d.genuine),cardReveal:reveal(d.questions,d.genuine),beforeQuestion:frame<d.questions,
  providerFrame:d.provider,details:d,cues:c};
}
