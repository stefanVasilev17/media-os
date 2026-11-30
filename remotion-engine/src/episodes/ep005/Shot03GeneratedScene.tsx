import React,{Suspense} from 'react';
import {AbsoluteFill,Img,useCurrentFrame,useVideoConfig} from 'remotion';
import {ThreeCanvas} from '@remotion/three';
import {OrthographicCamera,Vector3} from 'three';
import {ATBackground,AT_FONT} from '../../components/architectural-thinking/ATVisualPrimitives';
import {atGlossaryCardOpacity} from '../../components/architectural-thinking/ATReadableTermCardPolicy.mjs';
import {ATConsoleV2,ATCameraRigV2,ATTrafficPathV2,MachinedHousing} from './PremiumConsole';
import {ATOriginStorageV1,ATEdgeCacheV1,Rail,Packet,FileToken} from './PremiumCache';
import {shot03State,validateShot03,PREVIEW,pointAlong,CDN_TITLE,CDN_BODY,PREWARM_TITLE,PREWARM_BODY,CLIENT_PORT,EDGE_IN,EDGE_OUT,ORIGIN_PORT} from './Shot03State';
import type {Shot03Props,V3} from './Shot03State';
const WHITE='#E4EBF2',CYAN='#81D6E8',GREEN='#85D4A7',AMBER='#EDB65C',VIOLET='#BAA2F3',ORANGE='#F28C38';
const base:React.CSSProperties={fontFamily:AT_FONT,color:WHITE,fontWeight:600,letterSpacing:'-.025em'};
function project(position:V3,lookX:number,zoom:number){
 const camera=new OrthographicCamera(-960,960,540,-540,.1,100);camera.position.set(lookX+4.9,5.1,22);camera.zoom=zoom;camera.lookAt(lookX,1.65,0);camera.updateProjectionMatrix();camera.updateMatrixWorld();
 const p=new Vector3(...position).project(camera);return {left:960*(1+p.x),top:540*(1-p.y)};
}
function Label({position,lookX,zoom,children,opacity=1,color=WHITE,size=32}:{position:V3;lookX:number;zoom:number;children:React.ReactNode;opacity?:number;color?:string;size?:number}){
 return <div style={{position:'absolute',...project(position,lookX,zoom),transform:'translate(-50%,-50%)',opacity,color,fontSize:size,fontWeight:700,whiteSpace:'nowrap',textShadow:'0 2px 6px #07101b'}}>{children}</div>;
}
function Term({title,body,opacity}:{title:string;body:string;opacity:number}){
 return <div style={{position:'absolute',left:'50%',bottom:38,transform:'translateX(-50%)',opacity,width:'max-content',maxWidth:1720,display:'flex',alignItems:'center',gap:28,border:'2px solid '+ORANGE,borderRadius:14,background:'#111c29',padding:'12px 26px',boxSizing:'border-box'}}><div style={{flexShrink:0}}><div style={{fontSize:21,color:ORANGE,letterSpacing:2}}>TERM</div><div style={{fontSize:34,color:'#ffb76a',whiteSpace:'nowrap'}}>{title}</div></div><div style={{fontSize:30,lineHeight:1.2}}>{body}</div></div>;
}
export const Shot03GeneratedScene:React.FC<Shot03Props>=p=>{
 const frame=useCurrentFrame(),config=useVideoConfig();if(config.width!==1920||config.height!==1080||config.fps!==30||config.durationInFrames!==p.durationInFrames)throw Error('SHOT03_FORMAT');
 validateShot03(p,p.previewOnly===false);
 const s=shot03State(frame,p),c=p.cueFrames;
 const cdnAlpha=atGlossaryCardOpacity(frame,p.termStartFrame,c.SHOT03_B05);
 const prewarmAlpha=atGlossaryCardOpacity(frame,p.prewarmStartFrame,p.durationInFrames);
 const inherited=1-s.edge,lookX=s.lookX,zoom=s.zoom;
 const focus=s.hit?'CACHE HIT · FILE B':s.miss||s.demand?'CACHE MISS · FILE A':s.preload?'PRE-LOADING · PLAYER DISK':s.prewarm?'PRE-WARMING · EDGE CACHE':'';
 return <ATBackground><AbsoluteFill style={base}>
 <AbsoluteFill style={{background:'radial-gradient(ellipse at 38% 62%,#12283a80 0%,transparent 65%)'}}/>
 <ThreeCanvas width={1920} height={1080} orthographic camera={{position:[6,5,22],zoom,near:.1,far:100}} style={{backgroundColor:'transparent'}} gl={{alpha:true,antialias:true}}>
 <ATCameraRigV2 lookX={lookX} zoom={zoom}/>
 <ambientLight intensity={.68}/><hemisphereLight args={['#acc9dc','#13202c',.85]}/><directionalLight position={[-7,10,9]} color="#e6f4ff" intensity={3.1}/><directionalLight position={[8,6,-6]} color="#92d7ef" intensity={1.6}/><pointLight position={[-7,3,7]} color="#f0c4a0" intensity={9} distance={20}/>
 <Suspense fallback={null}><ATConsoleV2 progress={s.progress} storage={s.disk} position={[-2.35,0,1.1]}/></Suspense>
 {inherited>.005&&<group><MachinedHousing size={[.48,.18,2.1]} position={[10.2,.08,1.7]} color="#354450"/><ATTrafficPathV2 from={CLIENT_PORT} to={[10.2,.055,1.7]} frame={s.phase} opacity={inherited}/></group>}
 {s.origin>.005&&<ATOriginStorageV1 reveal={s.origin}/>}
 {s.edge>.005&&<><ATEdgeCacheV1 reveal={s.edge} hit={s.hit} miss={s.miss} prewarm={s.prewarm} prewarmT={s.prewarmT} demand={s.demand}/>
 <Rail from={CLIENT_PORT} to={EDGE_IN} opacity={.55*s.edge}/><Rail from={EDGE_OUT} to={ORIGIN_PORT} opacity={(s.miss||s.demand||s.prewarm ? .9 : .16)*s.edge}/>
 {s.hit&&s.hitT<1&&<Packet from={CLIENT_PORT} to={EDGE_IN} t={s.hitT} color={CYAN}/>}
 {s.hit&&s.hitT>=1&&s.hitReturn<1&&<Packet from={EDGE_IN} to={CLIENT_PORT} t={s.hitReturn} color={GREEN}/>}
 {s.miss&&s.missT<1&&<Packet from={CLIENT_PORT} to={EDGE_IN} t={s.missT} color={VIOLET}/>}
 {s.miss&&s.missT>=1&&<Packet from={EDGE_OUT} to={ORIGIN_PORT} t={s.fetchT} color={CYAN}/>}
 {s.preload&&frame<c.SHOT03_B06+40&&<Packet from={EDGE_IN} to={CLIENT_PORT} t={Math.min(1,(frame-c.SHOT03_B06)/40)} color={GREEN}/>}
 {s.prewarm&&s.prewarmT<1&&<Packet from={ORIGIN_PORT} to={EDGE_OUT} t={s.prewarmT} color={VIOLET}/>}
 {s.demand&&<><Packet from={EDGE_OUT} to={ORIGIN_PORT} t={s.pendingFetch} color={CYAN}/>{Array.from({length:s.waiting},(_,i)=><FileToken key={i} position={i===s.waiting-1?pointAlong([-.25,.31,1.7],[3.05-i*.56,.31,1.7],s.arrival):[3.05-i*.56,.31,1.7]} scale={.64} color={VIOLET}/>)}</>}
 </>}
 </ThreeCanvas>
 <div style={{position:'absolute',left:112,top:65,fontSize:27,color:'#a8bdcd',opacity:s.scope}}>REFERENCE ARCHITECTURE · Not Rockstar’s private configuration</div>
 <Label position={[10.7,3.55,1.2]} lookX={lookX} zoom={zoom} opacity={s.origin}>ORIGIN</Label>
 <Label position={[4.8,2.85,1.2]} lookX={lookX} zoom={zoom} opacity={s.edge}>EDGE CACHE</Label>
 <Label position={[4.18,-.42,2.35]} lookX={lookX} zoom={zoom} opacity={s.edge} color={s.prewarm&&s.prewarmT>=1?VIOLET:AMBER} size={27}>FILE A</Label>
 <Label position={[4.18,-.91,2.35]} lookX={lookX} zoom={zoom} opacity={s.edge} color={s.prewarm&&s.prewarmT>=1?VIOLET:AMBER} size={23}>{s.prewarm&&s.prewarmT>=1?'WARM':'EMPTY'}</Label>
 <Label position={[5.42,-.42,2.35]} lookX={lookX} zoom={zoom} opacity={s.edge} color={GREEN} size={27}>FILE B</Label>
 {focus&&<div style={{position:'absolute',left:'50%',top:150,transform:'translateX(-50%)',fontSize:57,color:s.hit?GREEN:s.miss||s.demand?AMBER:CYAN,fontWeight:750,whiteSpace:'nowrap'}}>{focus}</div>}
 {s.demand&&<div style={{position:'absolute',left:112,top:235,fontSize:34,color:AMBER}}>REQUESTS WAITING</div>}
 {cdnAlpha>0&&<Term title={CDN_TITLE} body={CDN_BODY} opacity={cdnAlpha}/>}
 {prewarmAlpha>0&&<Term title={PREWARM_TITLE} body={PREWARM_BODY} opacity={prewarmAlpha}/>}
 {frame===0&&p.previousLastFrameDataUri&&<Img src={p.previousLastFrameDataUri} style={{position:'absolute',inset:0,width:1920,height:1080}}/>}
 </AbsoluteFill></ATBackground>;
};
export const Ep005Shot03PreviewProps=PREVIEW;
