export const EP005_SHOT01_COMPOSITION='EP005-SHOT01-GTA-TRAFFIC-SHOCK-V1-VISUAL';
export const BEAT_IDS=['SHOT01_B01','SHOT01_B02','SHOT01_B03','SHOT01_B04','SHOT01_B05','SHOT01_B06','SHOT01_B07','SHOT01_B08'] as const;
export type BeatId=typeof BEAT_IDS[number];
export type CueFrames=Record<BeatId,number>;
export type Shot01Props={durationInFrames:number;cueFrames:CueFrames;termStartFrame:number;previewOnly:boolean;directorCpuApproved?:boolean;voiceTakeId?:string;expectedSourceCommit?:string;sourceSha256?:string;assetSha256?:string};
export const SOURCE_SHA='778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f';
export const NARRATION_SHA='a75243d0552935198ebcd68b0f8f6e60d559926a2ff75ff02cf0cfb222a47f7a';
export const TERM_TITLE='Peak Throughput';
export const TERM_BODY='The highest data transfer rate reached during a measured period.';
export const TERM_MIN_FRAMES= Math.ceil(Math.max(5.5,1.8+('TERM '+TERM_TITLE+' '+TERM_BODY).split(/\s+/).length/2.6)*30);
export const PREVIEW_PROPS:Shot01Props={durationInFrames:1800,cueFrames:{SHOT01_B01:0,SHOT01_B02:120,SHOT01_B03:300,SHOT01_B04:540,SHOT01_B05:810,SHOT01_B06:1110,SHOT01_B07:1380,SHOT01_B08:1620},termStartFrame:300,previewOnly:true};
const clamp=(v:number)=>Math.max(0,Math.min(1,v));
export const ease=(v:number)=>{const a=clamp(v);return a*a*(3-2*a);};
export const rise=(frame:number,start:number,frames=30)=>ease((frame-start)/Math.max(1,frames));
const interval=(frame:number,start:number,end:number,fade=24)=>rise(frame,start,fade)*(1-rise(frame,end-fade,fade));
export function validateShot01(p:Shot01Props,production=false){
 if(!Number.isInteger(p.durationInFrames)||p.durationInFrames<600||p.durationInFrames>9000)throw Error('EP005_DURATION_BOUND');
 if(!p.cueFrames||Object.keys(p.cueFrames).length!==8)throw Error('EP005_EIGHT_ALIGNED_CUES_REQUIRED');
 let prior=-1;
 for(const id of BEAT_IDS){const t=p.cueFrames[id];if(!Number.isInteger(t)||t<=prior||t>=p.durationInFrames-15)throw Error('EP005_CUE_ORDER_OR_BOUNDS '+id);prior=t;}
 if(!Number.isInteger(p.termStartFrame)||p.termStartFrame<p.cueFrames.SHOT01_B02+45||p.cueFrames.SHOT01_B04-p.termStartFrame<TERM_MIN_FRAMES)throw Error('EP005_TERM_READING_WINDOW_INSUFFICIENT');
 if(production&&(p.previewOnly!==false||p.directorCpuApproved!==true||p.sourceSha256!==SOURCE_SHA||!/^[a-f0-9]{40}$/.test(p.expectedSourceCommit??'')||!/^[a-f0-9]{64}$/.test(p.assetSha256??'')||!/^[a-f0-9-]{36}$/.test(p.voiceTakeId??'')))throw Error('EP005_EXACT_PRODUCTION_INPUT_REQUIRED');
}
export const CLIENT_FIELD_COUNT=12;
export const CLIENT_SCALE=.17;
export const TERM_BOTTOM=38;
export const TERM_MAX_HEIGHT=102;
export const TERM_TOP_MIN=1080-TERM_BOTTOM-TERM_MAX_HEIGHT;
export function clientFieldCell(index:number,frame:number,field:number,firstMetricFrame:number){
 const row=Math.floor(index/4),col=index%4;
 const reveal=ease((field-(index+1)*.025)/.07)*rise(frame,firstMetricFrame+col*15,12);
 const position:[number,number,number]=[4.1+2.08*col+.4*row,.22-1.03*row,-2.4+1.8*row];
 return {row,col,position,reveal,scale:CLIENT_SCALE*(.88+.12*reveal),visible:reveal>.005};
}
export function shot01State(frame:number,p:Shot01Props){
 const c=p.cueFrames;
 const f=Math.max(0,Math.min(p.durationInFrames-1,frame));
 const metric=interval(f,c.SHOT01_B02,p.termStartFrame,15);
 const term=interval(f,p.termStartFrame,c.SHOT01_B04,18);
 const storage=interval(f,c.SHOT01_B04,c.SHOT01_B05,30);
 const earlyField=interval(f,c.SHOT01_B02,c.SHOT01_B04,30)*.42;
 const wideField=interval(f,c.SHOT01_B05,c.SHOT01_B07+45,42);
 const field=Math.max(earlyField,wideField);
 const scope=interval(f,c.SHOT01_B06,c.SHOT01_B07,20);
 const calendar=rise(f,c.SHOT01_B07,45);
 const payoff=rise(f,c.SHOT01_B08,22);
 const progress=.25+.42*clamp(f/p.durationInFrames);
 const zoom=119-25*rise(f,c.SHOT01_B02,45)+12*storage-16*wideField+5*calendar;
 const lookX=1.65+1.25*rise(f,c.SHOT01_B02,45)-.7*storage+1.2*wideField-.85*calendar;
 const entrance=rise(f,0,Math.max(1,Math.min(24,c.SHOT01_B02)));
 return {metric,term,storage,field,scope,calendar,payoff,progress,zoom,lookX,entrance,frame:f};
}
