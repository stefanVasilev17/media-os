import React from 'react';
import {AbsoluteFill,Img,useCurrentFrame,useVideoConfig} from 'remotion';
import {ThreeCanvas} from '@remotion/three';
import {AT_FONT} from '../../components/architectural-thinking/ATVisualPrimitives';
import {ATCameraRigV4,Card,MachinedHousing,Solid,Transport} from './Shot02Hardware';
import {shot02Layout,cameraFor,project} from './shot02Layout';
import {COMPOSITION,requireProps,shot03State,type Props} from './shot03Timing';
export {COMPOSITION as EP0072_SHOT03_COMPOSITION};

// Isolated candidate: exact predecessor bytes are supplied by a future verified worker path.
// This schematic cutaway is a teaching model, not the physical layout of every EMV chip.
const CY='#27CFF5',GREEN='#46DBA2',AMBER='#FFB55F',WHITE='#F2F6FB';
const mix=(a:number,b:number,t:number)=>a+(b-a)*t;
const inherited=shot02Layout({widen:1,opening:1,compact:1,macro:1,nodeReveal:[1,1,1,1,1],labels:[true,true,true,true,true],comparison:false,settlement:false,decision:true,focus:'chip'});
function ChipCutaway({open}:{open:number}){
 const s=Math.max(.001,open);
 return <group position={[-2.25,-.2,0]} scale={s} rotation={[-.06,-.12,0]}>
  <MachinedHousing size={[3.9,2.1,.19]} position={[0,0,0]} color="#B68B44" alpha={1} roughness={.3}/>
  <MachinedHousing size={[3.65,1.87,.14]} position={[0,0,.2]} color="#193747" alpha={1}/>
  {[-1.28,1.28].map(x=><React.Fragment key={x}>{[-.64,0,.64].map(y=><Solid key={y} size={[.55,.32,.045]} position={[x,y,.30]} color="#E1B960" alpha={1}/>)}</React.Fragment>)}
  {[-.84,0,.84].map((x,i)=><group key={i} position={[x,.02,.37]}>
   <MachinedHousing size={[.76,.94,.18]} position={[0,0,0]} color={i===1?'#79664B':'#4F687A'} alpha={1}/>
   <MachinedHousing size={[.62,.76,.045]} position={[0,0,.12]} color={i===1?'#302A20':'#0B1C2A'} alpha={1}/>
   {Array.from({length:5},(_,k)=><Solid key={k} size={[.055,.15,.035]} position={[-.24+k*.12,-.49,.08]} color="#B5AA83" alpha={1}/>)}
   {i===0&&Array.from({length:4},(_,k)=><Solid key={k} size={[.38,.035,.02]} position={[0,-.21+k*.14,.16]} color={CY} alpha={.9} lit/>)}
   {i===1&&<><MachinedHousing size={[.38,.37,.09]} position={[0,-.06,.17]} color="#C5A361" alpha={1}/><mesh position={[0,.15,.22]}><torusGeometry args={[.14,.035,12,32,Math.PI]}/><meshStandardMaterial color="#D6BC84" metalness={.65} roughness={.32}/></mesh><Solid size={[.055,.09,.02]} position={[0,-.06,.23]} color="#241F17" alpha={1}/></>}
   {i===2&&<><mesh position={[0,0,.17]}><torusGeometry args={[.20,.04,12,48]}/><meshBasicMaterial color={AMBER} toneMapped={false}/></mesh><Solid size={[.13,.13,.04]} position={[0,0,.18]} color={AMBER} alpha={1} lit/></>}
  </group>)}
  {[-.42,.42].map(x=><Solid key={x} size={[.09,.04,.025]} position={[x,.02,.47]} color="#8AA8BA" alpha={1}/>)}
  <group position={[0,.78*open,.65+.28*open]} rotation={[-.38*open,0,0]}>
   <MachinedHousing size={[3.9,.46,.12]} position={[0,0,0]} color="#D4AE63" alpha={1}/>
   {[-1.2,-.4,.4,1.2].map(x=><Solid key={x} size={[.63,.32,.018]} position={[x,0,.078]} color="#E9C679" alpha={1}/>) }
  </group>
 </group>;
}
function Certificate({y,progress,index}:{y:number;progress:number;index:number}){
 return <group position={[2.3,y,0]} scale={Math.max(.001,progress)}>
  <MachinedHousing size={[2.35,.76,.12]} position={[0,0,0]} color="#6A8799" alpha={1}/>
  <MachinedHousing size={[2.19,.60,.06]} position={[0,0,.10]} color="#112634" alpha={1}/>
  <Solid size={[.06,.44,.03]} position={[-.94,0,.15]} color={index===0?AMBER:GREEN} alpha={1} lit/>
  {[-.15,0,.15].map((v,i)=><Solid key={i} size={[.55-i*.08,.025,.02]} position={[-.52,v,.16]} color="#9CBBCB" alpha={1}/>)}
  <mesh position={[.72,0,.17]}><torusGeometry args={[.15,.027,12,32]}/><meshBasicMaterial color={index===0?AMBER:GREEN} toneMapped={false}/></mesh>
 </group>;
}
export function Shot03GeneratedScene(props:Props){
 const frame=useCurrentFrame(),v=useVideoConfig(),t=requireProps(props,v.durationInFrames,v.fps,v.width,v.height),s=shot03State(frame,t);
 const cam={x:mix(inherited.cardCamera.x,0,s.transition),y:mix(inherited.cardCamera.y,0,s.transition),zoom:mix(inherited.cardCamera.zoom,180,s.transition)};
 const camera=cameraFor(cam),card={...inherited.card,position:[mix(0,-2.25,s.chip),mix(0,1.65,s.chip),0] as [number,number,number],scale:mix(1,.52,s.chip)};
 const certs=['Trusted CA public key','Issuer certificate','Chip certificate'];
 const ys=[1.05,-.05,-1.15];
 const reveal=(i:number)=>Math.max(0,Math.min(1,s.chain*3-i));
 const label=(x:number,y:number,text:string,alpha:number,color=WHITE)=>{const p=project([x,y,.35],camera);return <div key={text} style={{position:'absolute',left:p.x,top:p.y,transform:'translate(-50%, -50%)',opacity:alpha,color,fontSize:30,fontWeight:700,whiteSpace:'nowrap'}}>{text}</div>};
 if(frame<18)return <AbsoluteFill><Img src={props.previousLastFrameDataUri} style={{width:1920,height:1080,objectFit:'fill'}}/></AbsoluteFill>;
 return <AbsoluteFill style={{background:'radial-gradient(ellipse at 50% 52%,#132533 0%,#080E16 62%,#05090E 100%)',color:WHITE,fontFamily:AT_FONT,overflow:'hidden'}}>
  <ThreeCanvas width={1920} height={1080} orthographic camera={{position:[4.9,3.55,22],zoom:180,near:.1,far:100}} style={{backgroundColor:'transparent'}} gl={{alpha:true,antialias:true}}>
   <ATCameraRigV4 spec={cam}/><ambientLight intensity={.88}/><hemisphereLight args={['#D2E8F4','#1A2631',1.15]}/><directionalLight position={[-7,10,9]} color="#FFF0DB" intensity={3.4}/><directionalLight position={[8,6,-6]} color="#9CE1FF" intensity={2.1}/>
   <Card pose={card} reader={.65}/>{s.chip>0&&<ChipCutaway open={s.chip}/>}
   {ys.map((y,i)=>reveal(i)>0&&<Certificate key={i} y={y} progress={reveal(i)} index={i}/>)}
   {[0,1].map(i=>reveal(i+1)>0&&<Transport key={i} from={[3.23,ys[i]-.43,.12]} to={[3.23,ys[i+1]+.43,.12]} progress={reveal(i+1)} alpha={reveal(i+1)} color={AMBER}/>)}
  </ThreeCanvas>
  {s.chip>0&&<><div style={{position:'absolute',left:88,top:65,fontSize:66,fontWeight:800,opacity:s.chip}}>Local chip authentication</div>
   {label(-3.09,-1.5,'Secure processor',s.chip,CY)}{label(-2.25,-1.87,'Protected key storage',s.chip,AMBER)}{label(-1.41,-2.24,'Crypto engine',s.chip,WHITE)}</>}
  {s.distinction>0&&<div style={{position:'absolute',right:88,top:65,width:660,textAlign:'right',fontWeight:750,fontSize:36,color:AMBER,opacity:s.distinction}}>Authentication ≠ payment authorization</div>}
  {s.chain>0&&<><div style={{position:'absolute',left:1130,top:192,fontSize:42,fontWeight:800,opacity:s.chain}}>Signed certificate lineage</div>{certs.map((text,i)=>label(2.12,ys[i]-.51,text,reveal(i),WHITE))}</>}
  {s.rsa>0&&<div style={{position:'absolute',left:1110,top:890,width:710,display:'flex',gap:22,alignItems:'center',opacity:s.rsa,transform:'translateY('+((1-s.rsa)*14)+'px)'}}><span style={{fontWeight:850,color:AMBER,fontSize:72}}>RSA</span><span style={{fontSize:35,fontWeight:650}}>One possible public-key trust mechanism</span></div>}
  {s.predecessorOpacity>0&&<AbsoluteFill style={{opacity:s.predecessorOpacity}}><Img src={props.previousLastFrameDataUri} style={{width:1920,height:1080,objectFit:'fill'}}/></AbsoluteFill>}
 </AbsoluteFill>;
}
