import React from 'react';
import {AbsoluteFill,Img,useCurrentFrame,useVideoConfig} from 'remotion';
import {ThreeCanvas} from '@remotion/three';
import {Vector3,Matrix4} from 'three';
import {AT_FONT} from '../../components/architectural-thinking/ATVisualPrimitives';
import {V8_DARK_GRADE,V7_REQUEST,V7_RESPONSE,V7_TERMINAL_PORTS,V7_RACK_POINTS,type V4Vec,type V4Pose} from './premiumMotion';
import {MachinedHousing,Solid,Part,ATCameraRigV4,poseMatrix,Ground,Card,Terminal,Transport,Port,Infrastructure} from './Shot02Hardware';
import {shot02Layout,layoutViolations,HEADER,FOOTER,PANELS,COMPARISON,RSA_BADGE,presentationFor,APPROVED_BADGE,BOUNDARY_BADGE,ACCOUNT_BADGE} from './shot02Layout';
import {COMPOSITION,requireProps,shot02State,type Props,type Timeline} from './shot02Timing';
export {COMPOSITION as EP0072_SHOT02_COMPOSITION};
const WHITE='#E4EBF2',MUTED='#A8BDCD',AMBER='#FFB06A',RED='#F07583',CY=V7_REQUEST,GREEN=V7_RESPONSE;
const local=(m:Matrix4,p:V4Vec):V4Vec=>new Vector3(...p).applyMatrix4(m).toArray();
const rectStyle=(r:{left:number;top:number;right:number;bottom:number})=>({position:'absolute' as const,left:r.left,top:r.top,width:r.right-r.left,height:r.bottom-r.top,boxSizing:'border-box' as const});
function Unit({kind,p,active,decision}:{kind:number;p:V4Pose;active:boolean;decision:boolean}){
 const a=p.alpha,n=kind===2?3:kind===3?2:4,h=kind===3?2.45:3.60,w=kind===3?3.15:2.66;
 return <Part pose={p}>
  <MachinedHousing size={[w+.34,1.52,.14]} position={[0,-h/2-.16,-.16]} rotation={[-Math.PI/2,0,0]} color="#667683" alpha={a}/>
  <MachinedHousing size={[w,h,.88]} position={[0,0,0]} color="#354450" alpha={a} metalness={.66}/>
  <MachinedHousing size={[w-.16,h-.18,.12]} position={[0,0,.49]} color="#667683" alpha={a}/>
  <MachinedHousing size={[w-.28,h-.30,.05]} position={[0,0,.58]} color="#101c27" alpha={a} metalness={.23}/>
  {Array.from({length:n},(_,i)=>{const y=h*.32-i*h*.60/Math.max(1,n-1);return <group key={i} position={[0,y,.63]}>
   <MachinedHousing size={[w-.46,.48,.10]} position={[0,0,0]} color="#263b49" alpha={a}/>
   {Array.from({length:5},(_,k)=><Solid key={k} size={[.035,.25,.034]} position={[-w*.33+k*.12,0,.075]} color="#59707E" alpha={a}/>)}
   <Solid size={[.35,.043,.023]} position={[.46,0,.075]} color={kind===4&&decision?GREEN:CY} alpha={a*(kind===4&&decision?.94:active?.94:.48)} lit/>
  </group>})}
  {kind===3&&<><MachinedHousing size={[1.1,.42,.14]} position={[0,0,.77]} color="#203D4C" alpha={a}/><Solid size={[.72,.035,.02]} position={[0,0,.86]} color={CY} alpha={a*(active?1:.4)} lit/></>}
  <Port position={[-w/2,.10,.65]} rotation={[0,-Math.PI/2,0]} color={CY} active={active?1:0}/>
  <Port position={[w/2,.10,.65]} rotation={[0,Math.PI/2,0]} color={CY} active={active?1:0}/>
  <Port position={[-w/2,-.55,.65]} rotation={[0,-Math.PI/2,0]} color={GREEN} active={decision?1:0}/>
  <Port position={[w/2,-.55,.65]} rotation={[0,Math.PI/2,0]} color={GREEN} active={decision?1:0}/>
 </Part>;
}
function ProofMiniWorld({declined,genuine,allow}:{declined:boolean;genuine:boolean;allow:boolean}){
 return <div data-visual-region="comparison" style={{...rectStyle(COMPARISON),display:'flex',gap:30,justifyContent:'center',alignItems:'flex-start'}}>
  {[{title:'AUTHENTICATION',question:'Is this card genuine?',color:declined?GREEN:CY,visible:genuine,status:declined?'GENUINE CARD':null},
    {title:'AUTHORIZATION',question:'Allow this purchase?',color:declined?RED:AMBER,visible:allow,status:declined?'DECLINED':null}].map(m=>
   <div key={m.title} data-visual-region={m.title.toLowerCase()} style={{flex:'0 0 auto',width:'max-content',maxWidth:760,boxSizing:'border-box',padding:'15px 24px',border:'2px solid '+m.color,borderRadius:15,background:'linear-gradient(155deg,#1a2934,#0a1219 66%)',boxShadow:'0 14px 36px #0008',opacity:m.visible?1:0}}>
    <div style={{color:m.color,fontSize:34,lineHeight:1.12,fontWeight:760,letterSpacing:1.1}}>{m.title}</div>
    <div style={{fontSize:40,lineHeight:1.16,fontWeight:650,marginTop:7,color:WHITE,whiteSpace:'nowrap'}}>{m.question}</div>
    {m.status&&<div style={{fontSize:40,lineHeight:1.12,color:m.color,fontWeight:790,marginTop:6}}>{m.status}</div>}
   </div>)}
 </div>;
}
function PaymentWorld({frame,t,previous}:{frame:number;t:Timeline;previous:string}){
 const s=shot02State(frame,t),d=t.detailFrames;
 // The actual locked V10 PNG still covers frame 0, as in V1.2.
 const layout=shot02Layout(s),{camera,objects,labelBoxes,visible,base}=layout;
 const [terminal,provider,...nodes]=objects,matrices=objects.map(poseMatrix);
 const macro=s.macro,presentation=presentationFor(frame,t);
 const failures=layoutViolations(s,layout);
 if(failures.length)throw Error('EP0072_SHOT02_V2_LAYOUT:'+frame+':'+failures.join(';'));
 const inputPorts:V4Vec[]=[V7_TERMINAL_PORTS.request,V7_RACK_POINTS.intake,[-1.33,.10,.65],[-1.575,.10,.65],[-1.33,.10,.65]];
 const outputPorts:V4Vec[]=[V7_TERMINAL_PORTS.request,[2.785,.10,.76],[1.33,.10,.65],[1.575,.10,.65],[1.33,.10,.65]];
 const returnIn:V4Vec[]=[V7_TERMINAL_PORTS.response,[2.785,-.55,.76],[1.33,-.55,.65],[1.575,-.55,.65],[1.33,-.55,.65]];
 const returnOut:V4Vec[]=[V7_TERMINAL_PORTS.response,V7_RACK_POINTS.outlet,[-1.33,-.55,.65],[-1.575,-.55,.65],[-1.33,-.55,.65]];
 const traffic={request:0,ingress:s.request[0],compute:s.request[1],egress:s.request[1],response:s.response[0],visibility:1};
 const active=s.focus==='opening'?0:s.focus==='account'?1:s.focus==='provider'?1:s.focus==='route'?s.labels[4]?4:s.labels[3]?3:2:4;
 const title=frame<d.account?'Follow the payment':s.focus==='account'?'Visa is not your bank':s.focus==='provider'?'The payment request':s.focus==='route'?'The authorization route':s.focus==='decision'?'The issuer decides':s.focus==='boundary'?'Different responsibilities':s.comparison?(s.declined?'Genuine does not mean approved':'Two different questions'):s.settlement?'Approval is not settlement':'Back to the chip';
 const footer=frame<d.account?'The next step is inside the infrastructure.':s.focus==='account'?'Account context is separate from network routing.':s.focus==='provider'?'Payment data, not a transfer of funds.':s.focus==='route'?'Illustrative online authorization path.':s.focus==='decision'?'The issuer normally decides whether to approve.':s.focus==='boundary'?'A local failure does not prove a system-wide failure.':s.comparison?s.declined?'Illustrative example — genuine does not guarantee approved.':'Card authenticity and purchase permission are different.':s.settlement?'Later financial processes are not shown as completed.':'One possible trust mechanism in supported designs.';
 return <AbsoluteFill style={{background:V8_DARK_GRADE.base,overflow:'hidden',fontFamily:AT_FONT,color:WHITE}}>
  <div aria-hidden style={{position:'absolute',inset:0,background:'radial-gradient(ellipse 66% 53% at 50% 56%,'+V8_DARK_GRADE.focus+' 0%,'+V8_DARK_GRADE.mid+' 42%,'+V8_DARK_GRADE.base+' 100%)'}}/>
  <ThreeCanvas width={1920} height={1080} orthographic camera={{position:[4.9,3.55,22],zoom:112,near:.1,far:100}} style={{backgroundColor:'transparent',opacity:1-macro*.90}} gl={{alpha:true,antialias:true}}>
   <ATCameraRigV4 spec={camera}/>
   <ambientLight intensity={.83}/><hemisphereLight args={['#acc9dc','#13202c',1.05]}/><directionalLight position={[-7,10,9]} color="#e6f4ff" intensity={3.65}/><directionalLight position={[8,6,-6]} color="#92d7ef" intensity={2.15}/><pointLight position={[-7,3,7]} color="#f0c4a0" intensity={9} distance={20}/>
   <Ground pose={terminal} r={1.58} bottom={-2.50}/><Ground pose={provider} r={2.8} bottom={-1.98}/>
   <Terminal pose={terminal} reader={0} tap={1} verdict={1} frame={928+frame} handoff={1}/>
   <Infrastructure pose={provider} traffic={traffic}/>
   {nodes.map((p,i)=><React.Fragment key={i}><Ground pose={p} r={1.65} bottom={-1.9}/><Unit kind={i+2} p={p} active={active===i+2&&frame>=d.acquiring} decision={s.decision}/></React.Fragment>)}
   {frame>=d.provider&&<><Part pose={provider}><Port position={[2.68,.10,.76]} rotation={[0,Math.PI/2,0]} color={CY} active={s.request[1]}/><Port position={[2.68,-.55,.76]} rotation={[0,Math.PI/2,0]} color={GREEN} active={s.response[1]}/></Part></>}
   {Array.from({length:4},(_,i)=>{
    const a=objects[i+1].alpha*(1-macro)*((s.comparison||s.settlement)? .88 : 1);
    return <React.Fragment key={i}>
     {i===0||s.labels[i+1]?<Transport from={local(matrices[i],outputPorts[i])} to={local(matrices[i+1],inputPorts[i+1])} progress={s.request[i]} alpha={a*.9} color={CY} bend={.10}/>:null}
     {s.decision&&<Transport from={local(matrices[i+1],returnOut[i+1])} to={local(matrices[i],returnIn[i])} progress={s.response[i]} alpha={a*.82} color={GREEN} bend={-.12}/>}
    </React.Fragment>;
   })}
  </ThreeCanvas>
  {macro>0&&<AbsoluteFill style={{opacity:macro}}><ThreeCanvas width={1920} height={1080} orthographic camera={{position:[4.9,3.55,22],zoom:112,near:.1,far:100}} style={{backgroundColor:'transparent'}} gl={{alpha:true,antialias:true}}><ATCameraRigV4 spec={layout.cardCamera}/><ambientLight intensity={.90}/><hemisphereLight args={['#d2e8f4','#1a2631',1.15]}/><directionalLight position={[-7,10,9]} color="#fff0db" intensity={3.4}/><directionalLight position={[8,6,-6]} color="#9ce1ff" intensity={2.1}/><Card pose={layout.card} reader={.65}/></ThreeCanvas></AbsoluteFill>}
  <div data-visual-region="header" style={{...rectStyle(HEADER),opacity:1-s.predecessorOpacity}}>
   <div style={{fontSize:27,fontWeight:700,letterSpacing:2,color:AMBER}}>HYPOTHETICAL SCENARIO · PAYMENT ARCHITECTURE</div>
   <div style={{fontSize:72,lineHeight:1.04,fontWeight:800,letterSpacing:'-.036em',color:WHITE,marginTop:13}}>{title}</div>
   <div style={{width:144,height:3,marginTop:18,background:presentation.approved?GREEN:CY,borderRadius:3}}/>
  </div>
  {macro<.08&&<svg width="1920" height="1080" viewBox="0 0 1920 1080" style={{position:'absolute',inset:0,pointerEvents:'none',opacity:1-macro}}>
   {labelBoxes.map((b,i)=>{const label=['POS terminal',s.labels[1]?'Payment provider':'Payment infrastructure','Acquiring side','Visa Network','Issuing Bank'][i];return visible[i]?<text key={i} data-visual-region={'node-label-'+i} x={(b.left+b.right)/2} y={base} textAnchor="middle" fill={WHITE} fontSize={i===1&&!s.labels[1]?27:30} fontWeight="680">{label}</text>:null;})}
   {s.focus==='account'&&<g><rect x={ACCOUNT_BADGE.left} y={ACCOUNT_BADGE.top} width={ACCOUNT_BADGE.right-ACCOUNT_BADGE.left} height={ACCOUNT_BADGE.bottom-ACCOUNT_BADGE.top} rx="10" fill="#121D26" stroke="#667987" strokeWidth="1.5"/><text x={(ACCOUNT_BADGE.left+ACCOUNT_BADGE.right)/2} y={ACCOUNT_BADGE.top+46} fill={MUTED} textAnchor="middle" fontSize="31">Account context ≠ Network</text></g>}
   {presentation.approved&&<g><rect x={APPROVED_BADGE.left} y={APPROVED_BADGE.top} width={APPROVED_BADGE.right-APPROVED_BADGE.left} height={APPROVED_BADGE.bottom-APPROVED_BADGE.top} rx="12" fill="#102B22" stroke={GREEN} strokeWidth="2"/><text x={(APPROVED_BADGE.left+APPROVED_BADGE.right)/2} y={APPROVED_BADGE.top+47} textAnchor="middle" fill={GREEN} fontSize="36" fontWeight="750">APPROVED</text></g>}
   {s.focus==='boundary'&&<g><rect x={BOUNDARY_BADGE.left} y={BOUNDARY_BADGE.top} width={BOUNDARY_BADGE.right-BOUNDARY_BADGE.left} height={BOUNDARY_BADGE.bottom-BOUNDARY_BADGE.top} rx="12" fill="#211A14" stroke={AMBER} strokeWidth="2"/><text x={(BOUNDARY_BADGE.left+BOUNDARY_BADGE.right)/2} y={BOUNDARY_BADGE.top+49} textAnchor="middle" fill={AMBER} fontSize="35" fontWeight="680">Separate responsibilities</text></g>}
  </svg>}
  {s.comparison&&<ProofMiniWorld declined={s.declined} genuine={s.genuine} allow={s.allow}/>}
  {s.settlement&&<div data-visual-region="settlement" style={{...rectStyle(PANELS),left:250,width:1420,display:'flex',gap:25,alignItems:'center',opacity:presentation.settlementOpacity}}>
   <div style={{flex:1,padding:'28px 30px',border:'2px solid '+GREEN,borderRadius:16,background:'#10261F',color:GREEN,fontSize:36,fontWeight:750}}>AUTHORIZATION<div style={{fontSize:40,marginTop:8}}>Approved</div></div>
   <div style={{fontSize:36,color:MUTED}}>≠</div>
   <div style={{flex:1,padding:'28px 30px',border:'2px dashed #82919E',borderRadius:16,background:'#141E27',color:MUTED,fontSize:36,fontWeight:750}}>SETTLEMENT<div style={{fontSize:40,marginTop:8}}>Later</div></div>
  </div>}
  {macro>.6&&<><div data-visual-region="chip-label" style={{...rectStyle(layout.callout),display:'flex',alignItems:'center',justifyContent:'center',background:'#0E1B24',border:'2px solid '+CY,borderRadius:12,color:WHITE,fontSize:38,fontWeight:730}}>EMV chip</div>{s.rsa&&<div data-visual-region="rsa-label" style={{...rectStyle(RSA_BADGE),width:'max-content',height:'auto',maxWidth:350,background:'#171C23',border:'2px solid '+AMBER,borderRadius:12,padding:'12px 18px',color:AMBER,fontSize:32,lineHeight:1.1,fontWeight:760}}>RSA<div style={{fontSize:24,lineHeight:1.18,color:WHITE,marginTop:5,fontWeight:600}}>Possible trust mechanism</div></div>}</>}
  <div data-visual-region="footer" style={{...rectStyle(FOOTER),width:'max-content',maxWidth:FOOTER.right-FOOTER.left,height:'auto',minHeight:80,display:'flex',alignItems:'center',gap:25,border:'2px solid '+AMBER,borderRadius:18,background:'linear-gradient(115deg,#302218,#141C28 54%)',padding:'14px 26px',opacity:(1-s.predecessorOpacity)*presentation.footerOpacity}}>
   <div style={{borderRight:'1px solid #B47749',paddingRight:28,flexShrink:0,fontSize:34,fontWeight:750,color:AMBER}}>PAYMENT PATH</div><div style={{fontSize:34,fontWeight:550,color:WHITE,lineHeight:1.18,minWidth:0}}>{footer}</div>
  </div>
  {s.predecessorOpacity>0&&<AbsoluteFill style={{opacity:s.predecessorOpacity}}><Img src={previous} style={{width:1920,height:1080,objectFit:'fill'}}/></AbsoluteFill>}
 </AbsoluteFill>;
}
export function Shot02GeneratedScene(props:Props){
 const frame=useCurrentFrame(),v=useVideoConfig(),timeline=requireProps(props,v.durationInFrames,v.fps,v.width,v.height);
 return <PaymentWorld frame={frame} t={timeline} previous={props.previousLastFrameDataUri}/>;
}
