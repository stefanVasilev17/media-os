
import React from 'react';
import {AbsoluteFill,Img,useCurrentFrame,useVideoConfig} from 'remotion';
import {AT_FONT} from '../../components/architectural-thinking/ATVisualPrimitives';
import {EP001IPhoneShell} from './Shot01IPhone';
export const EP007_SHOT06_COMPOSITION='EP007-SHOT06-AUTHENTICATION-V1-VISUAL';
export const EP007_SOURCE_SHA='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104';
export const EP007_SHOT06_PREVIOUS_SOURCE='b20d9386b269049c673ac2051236d3ccc13f55f8';
const IDS=['S06_B01','S06_B02','S06_B03','S06_B04','S06_B05','S06_B06','S06_B07','S06_B08','S06_B09','S06_B10'];
type Props={durationInFrames:number;cueFrames:Record<string,number>;previewOnly:boolean;directorCpuApproved?:boolean;voiceTakeId?:string;expectedSourceCommit?:string;sourceSha256?:string;episodeKey?:string;shotKey?:string;previousRenderId?:string;previousSourceCommit?:string;previousVideoSha256?:string;previousFrameCount?:number;previousLastEncodedFrame?:number;previousLastFrameDataUri?:string};
const UUID=/^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$/;
const SHA=/^[a-f0-9]{64}$/;
const CY='#38CBE0',OR='#FF9D42',WHITE='#ECF4F8',AMBER='#F5C45B',GREEN='#35D6A0',MUTED='#A3BFCE',VI='#B7A2FF';
const clamp=(v:number)=>Math.max(0,Math.min(1,v));
const smooth=(v:number)=>{const a=clamp(v);return a*a*(3-2*a)};
function Panel({x,y,w,h,accent='#53798B',children}:{x:number;y:number;w:number;h:number;accent?:string;children:React.ReactNode}){
 return <g transform={`translate(${x} ${y})`}><rect x="3" y="6" width={w} height={h} rx="17" fill="#04111C" opacity=".65"/><rect width={w} height={h} rx="17" fill="url(#panel06)" stroke={accent} strokeWidth="2"/><path d={`M18 5 H${w-18}`} stroke="#D3E5EF" strokeWidth="1.3" opacity=".15"/>{children}</g>
}
function Label({x,y,w,text,color=OR,opacity=1,size=27}:{x:number;y:number;w:number;text:string;color?:string;opacity?:number;size?:number}){
 return <g opacity={opacity} transform={`translate(${x} ${y})`}><rect x={-w/2} y="-26" width={w} height="52" rx="12" fill="#102B39" stroke={color} strokeWidth="1.8"/><text y="9" fill={color} textAnchor="middle" fontSize={size} fontWeight="650">{text}</text></g>
}
function Lock({x,y,scale=1,color=CY}:{x:number;y:number;scale?:number;color?:string}){
 return <g transform={`translate(${x} ${y}) scale(${scale})`}><path d="M-19 -3 V-18 A19 19 0 0 1 19 -18 V-3" stroke={color} strokeWidth="6" fill="none" strokeLinecap="round"/><rect x="-28" y="-3" width="56" height="43" rx="8" fill={color}/><circle cy="13" r="5" fill="#123341"/><path d="M0 16 V25" stroke="#123341" strokeWidth="4" strokeLinecap="round"/></g>
}
function Mark({x,y,color=GREEN}:{x:number;y:number;color?:string}){return <path d={`M${x-10} ${y} l7 7 15 -16`} fill="none" stroke={color} strokeWidth="4.5" strokeLinecap="round" strokeLinejoin="round"/>}
function Key({x,y,color=AMBER}:{x:number;y:number;color?:string}){return <g transform={`translate(${x} ${y})`} fill="none" stroke={color} strokeWidth="6" strokeLinecap="round" strokeLinejoin="round"><circle cx="-19" cy="-2" r="14"/><path d="M-5 -2 H27 V10 H17 V-2 M8 -2 V6"/></g>}
function Rail({d,f,color=CY,opacity=1,active=1,reverse=false,dashed=false}:{d:string;f:number;color?:string;opacity?:number;active?:number;reverse?:boolean;dashed?:boolean}){
 return <g opacity={opacity}><path d={d} fill="none" stroke="#071722" strokeWidth="13" strokeLinecap="round" strokeLinejoin="round"/><path d={d} fill="none" stroke={color} strokeWidth="4.5" strokeLinecap="round" strokeLinejoin="round" strokeDasharray={dashed?'10 9':undefined} opacity={.45+.55*active}/><path d={d} fill="none" stroke="#E8FAFF" strokeWidth="3" strokeDasharray="9 62" strokeDashoffset={(reverse?1:-1)*f*2.7} strokeLinecap="round" opacity={active*.65}/></g>
}
function Packet({x,y,text,color=CY,opacity=1,w=190}:{x:number;y:number;text:string;color?:string;opacity?:number;w?:number}){
 return <g opacity={opacity} transform={`translate(${x} ${y})`}><rect x={-w/2} y="-28" width={w} height="56" rx="13" fill="#183B4B" stroke={color} strokeWidth="2"/><Lock x={-w/2+26} y={-3} scale={.42} color={color}/><text x="15" y="8" fontSize="22" fontWeight="650" textAnchor="middle" fill={WHITE}>{text}</text></g>
}
function Certificate({x,y,valid}:{x:number;y:number;valid:boolean}){
 return <g transform={`translate(${x} ${y})`}><rect x="4" y="5" width="220" height="96" rx="10" fill="#081D2B"/><rect width="220" height="96" rx="10" fill="url(#paper06)" stroke="#9EB8C6" strokeWidth="1.8"/><text x="18" y="29" fontSize="23" fontWeight="700" fill="#203C4A">Certificate</text><path d="M18 46 h120 M18 61 h105 M18 76 h89" stroke="#668C9F" strokeWidth="5" strokeLinecap="round"/><circle cx="185" cy="63" r="18" fill={valid?'#2A7F69':'#7893A0'}/>{valid?<Mark x={185} y={64} color="#E9FAF3"/>:<path d="M178 63 H192" stroke="#E9FAF3" strokeWidth="3"/>}</g>
}
function Peer({f}:{f:number}){
 return <g transform="translate(1492 309)">
 {Array.from({length:5},(_,i)=><g key={i} transform={`translate(0 ${i*57})`}><rect x="7" y="8" width="304" height="51" rx="6" fill="#08151E"/><rect width="304" height="51" rx="6" fill="url(#server06)" stroke="#8195A4" strokeWidth="1.5"/><rect x="15" y="12" width="195" height="27" rx="4" fill="#142835"/>{Array.from({length:13},(_,j)=><path key={j} d={`M${23+j*14} 17 V34`} stroke="#536B79" strokeWidth="3"/>)}{[0,1,2].map(j=><circle key={j} cx={246+j*20} cy="25" r="5" fill={AMBER} opacity={.45+.5*(.5+.5*Math.sin(f*.08+i+j))}/>)}</g>)}
 <text x="152" y="325" fontSize="31" fontWeight="700" textAnchor="middle" fill={WHITE}>Unverified peer</text>
 <Label x={152} y={365} w={330} text="Identity not verified" color={AMBER} size={24}/>
 </g>
}
function BankFacade({opacity}:{opacity:number}){
 return <g opacity={opacity}>
 <path d="M1190 206 L1520 91 L1838 206 V500 H1190Z" fill="url(#bankBack)" stroke="#4F6576" strokeWidth="1.8"/>
 <path d="M1180 202 L1520 78 L1848 202 L1838 225 L1520 113 L1190 225Z" fill="url(#bankStone)" stroke="#8495A1" strokeWidth="1.5"/>
 <path d="M1190 225 H1838 V500 H1190Z" fill="#102331"/>
 {Array.from({length:6},(_,i)=><g key={i}>
 <rect x={1210+i*101} y="246" width="73" height="248" rx="1" fill="url(#bankGlass)" stroke="#47606E" strokeWidth="1.2"/>
 <path d={`M${1246+i*101} 248 V494 M${1210+i*101} 322 H${1283+i*101}`} stroke="#A8A89B" strokeWidth="1.3" opacity=".33"/>
 <path d={`M${1198+i*107} 226 H${1217+i*107} V502 H${1198+i*107}Z`} fill="url(#bankStone)" stroke="#405766"/>
 </g>)}
 <path d="M1190 500 H1838" stroke="#5C717D" strokeWidth="2"/>
 <g transform="translate(1520 139)" fill="none" stroke="#C9B89A" strokeWidth="2.5">
 <path d="M-20 1 L0 -10 L20 1Z M-18 5 H18 M-19 20 H19 M-22 24 H22 M-13 6 V18 M0 6 V18 M13 6 V18"/>
 </g>
 <text x="1520" y="194" fill="#E0D3BA" fontSize="30" fontWeight="700" letterSpacing="5" textAnchor="middle">BANK</text>
 </g>;
}

export const Shot06GeneratedScene:React.FC<Props>=p=>{
 const f=useCurrentFrame(),v=useVideoConfig(),n=p.durationInFrames,c=p.cueFrames;
 if(v.width!==1920||v.height!==1080||v.fps!==30||v.durationInFrames!==n||!Number.isSafeInteger(n)||n<600||n>9000||p.previewOnly!==false||p.directorCpuApproved!==true||p.sourceSha256!==EP007_SOURCE_SHA||p.episodeKey!=='EP007'||p.shotKey!=='SHOT06'||!/^[a-f0-9]{40}$/.test(p.expectedSourceCommit??'')||!UUID.test(p.voiceTakeId??''))throw Error('EP007_SHOT06_EXACT_PRODUCTION_INPUT_REQUIRED');
 if(!c||Object.keys(c).length!==10||IDS.some((id,i)=>!Number.isSafeInteger(c[id])||c[id]<0||c[id]>=n||(i>0&&c[id]<=c[IDS[i-1]])))throw Error('EP007_SHOT06_REAL_CUE_CLOCK_REQUIRED');
 const prevFrames=p.previousFrameCount??0;
 if(!UUID.test(p.previousRenderId??'')||p.previousSourceCommit!==EP007_SHOT06_PREVIOUS_SOURCE||!Number.isSafeInteger(prevFrames)||prevFrames<600||prevFrames>9000||p.previousLastEncodedFrame!==prevFrames-1||!SHA.test(p.previousVideoSha256??'')||!p.previousLastFrameDataUri?.startsWith('data:image/png;base64,'))throw Error('EP007_SHOT06_ACTUAL_LOCKED_PREDECESSOR_REQUIRED');






 const [a,b,d,e,g,h,j,k,l,m]=IDS.map(id=>c[id]);
 const rise=(at:number,len=20)=>smooth((f-at)/Math.max(1,len));
 const fade=(at:number,len=20)=>1-rise(at,len);
 const seam=Math.min(32,Math.max(12,a+9)),seamOpacity=1-smooth(f/seam);
 const opening=rise(4,24),unknown=fade(g,24),bank=rise(g,24);
 const observer=rise(d,24)*fade(g,24),question=rise(e,20)*fade(g,24);
 const auth=rise(g,22),signing=rise(h,22),proof=rise(j,20);
 const valid=rise(k,20),encryptionFocus=rise(l,20),authFocus=rise(m,20);
 const dataActive=(1-rise(e,15))*unknown+valid*.92;
 const proofActive=proof*(.4+.6*(.5+.5*Math.sin(f*.045)));
 const isVerified=f>=k+18;
 const packetTravel=(index:number)=>{const travel=145;const t=((f-(index*49))%travel+travel)%travel/travel;return {x:452+t*888,opacity:Math.min(1,t*12,(1-t)*12)}};
 const authStatus=isVerified?GREEN:AMBER;
 return <AbsoluteFill style={{background:'radial-gradient(ellipse at 50% 25%,#173b4c 0%,#102839 50%,#071522 100%)',fontFamily:AT_FONT,color:WHITE,overflow:'hidden'}}>
 <div style={{position:'absolute',inset:0,opacity:opening}}>
 <EP001IPhoneShell frame={f} placement={{position:'absolute',left:72,top:265,width:432,height:900,transform:'scale(.65)',transformOrigin:'top left'}}>
 <svg width="100%" height="100%" viewBox="0 0 390 800">
 <text x="195" y="102" fill={WHITE} textAnchor="middle" fontWeight="650" fontSize="30">{f>=g&&!isVerified?'Bank connection':'Encrypted connection'}</text>
 <Lock x={195} y={228} scale={1.35}/>
 <text x="195" y="330" fill={CY} textAnchor="middle" fontWeight="700" fontSize="42">{f>=g&&!isVerified?'Checking':'Encrypted'}</text>
 <rect x="23" y="385" width="344" height="159" rx="22" fill="#132D3D" stroke={authStatus} strokeWidth="2.5"/>
 <text x="195" y="431" fill={MUTED} textAnchor="middle" fontWeight="600" fontSize="28">Server identity</text>
 <text x="195" y="485" fill={authStatus} textAnchor="middle" fontWeight="700" fontSize={isVerified?38:29}>{isVerified?'Verified':f>=g?'Checking identity':'Not verified'}</text>
 {isVerified&&<Mark x={195} y={518}/>}
 <text x="195" y="609" fill={MUTED} fontSize="26" textAnchor="middle">{isVerified?'Bank endpoint':f>=g?'Bank example':'Unknown peer'}</text>
 </svg>
 </EP001IPhoneShell>
 <svg width="1920" height="1080" viewBox="0 0 1920 1080" style={{position:'absolute',inset:0}}>
 <defs>
 <linearGradient id="panel06" x1="0" y1="0" x2="0" y2="1"><stop stopColor="#284657"/><stop offset="1" stopColor="#142A38"/></linearGradient>
 <linearGradient id="server06" x1="0" y1="0" x2="0" y2="1"><stop stopColor="#738C9B"/><stop offset=".18" stopColor="#3B5261"/><stop offset="1" stopColor="#1C303E"/></linearGradient>
 <linearGradient id="paper06" x1="0" y1="0" x2="0" y2="1"><stop stopColor="#EFF4F6"/><stop offset="1" stopColor="#B9CCD5"/></linearGradient>
 <linearGradient id="bankStone" x1="0" y1="0" x2="1" y2="0"><stop stopColor="#2D4353"/><stop offset=".38" stopColor="#61717A"/><stop offset="1" stopColor="#283C4A"/></linearGradient>
 <linearGradient id="bankBack" x1="0" y1="0" x2="0" y2="1"><stop stopColor="#354C5B"/><stop offset="1" stopColor="#132633"/></linearGradient>
 <linearGradient id="bankGlass" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#31434A"/><stop offset=".48" stopColor="#22323A"/><stop offset="1" stopColor="#695643"/></linearGradient>
 </defs>
 <rect x="490" y="42" width="940" height="77" rx="16" fill="#0E2332" stroke={OR} strokeWidth="2.5"/><text x="960" y="92" textAnchor="middle" fill={OR} fontSize="42" fontWeight="700">Encryption ≠ Authentication</text>
 <text x="960" y="169" textAnchor="middle" fill={MUTED} fontSize="30" fontWeight="500">Two distinct security responsibilities</text>
 <text x="212" y="881" fontSize="28" fill={MUTED} fontWeight="550" textAnchor="middle">Your device</text>
 <Label x={939} y={251} w={795} color={CY} text={encryptionFocus>.5?'Encryption — protects the conversation':'Encryption'} size={29}/>
 <g opacity={unknown}><Peer f={f}/><Label x={1644} y={252} w={365} color={AMBER} text="Unverified example" size={26}/><g opacity={rise(b,20)}><text x="1644" y="749" fontSize="27" fill={MUTED} textAnchor="middle">Intended identity: bank</text></g></g>
 <g opacity={bank}><rect x="1438" y="279" width="410" height="622" rx="22" fill="#0F2534" fillOpacity=".30" stroke={isVerified?GREEN:'#527486'} strokeWidth="1.8" strokeDasharray="10 8"/><Label x={1644} y={252} w={365} color={isVerified?GREEN:OR} text={isVerified?'Verified bank':'Bank example'} size={26}/><g transform="translate(748 236) scale(.59 .84)"><BankFacade opacity={1}/></g><text x="1645" y="700" fontSize="26" fontWeight="550" fill={MUTED} textAnchor="middle">Bank server</text></g>
 <Rail d="M353 420 H1438" f={f} active={dataActive}/><Rail d="M1438 420 H1492" f={f} opacity={unknown} active={dataActive}/>
 <path d="M1424 410 L1438 420 L1424 430" fill="none" stroke={CY} strokeWidth="5" strokeLinecap="round" strokeLinejoin="round"/>
 <Label x={939} y={331} w={329} color={CY} text="Encrypted messages" size={25}/>
 {[0,1,2].map((i)=>{const q=packetTravel(i);return <Packet key={i} x={dataActive>.2?q.x:564+i*369} y={420} text={['A7 F3 D9 …','8B 4C 12 …','E2 96 A1 …'][i]} opacity={dataActive>.2?q.opacity:.72}/>})}
 <g opacity={observer}>
 <Rail d="M974 420 V493" f={f} color={AMBER} dashed active={.8}/>
 <path d="M966 484 L974 495 L982 484" fill="none" stroke={AMBER} strokeWidth="4"/>
 <Panel x={804} y={500} w={340} h={65} accent="#A78B4B"><Lock x={31} y={27} scale={.55} color={AMBER}/><text x="184" y="41" textAnchor="middle" fill={AMBER} fontSize="20" fontWeight="650">Observer: unreadable data</text></Panel>
 </g>
 <g opacity={question}><rect x="1470" y="293" width="348" height="388" rx="20" fill="none" stroke={AMBER} strokeWidth="3"/><Label x={938} y={548} w={540} text="Who is on the other side?" color={AMBER} size={29}/></g>
 <g opacity={auth}>
 <Label x={900} y={624} w={850} color={authFocus>.5?GREEN:OR} text={authFocus>.5?'Authentication — proves who is on the other side':'Authentication'} size={28}/>
 <Panel x={435} y={682} w={364} h={182} accent={isVerified?GREEN:'#5C8B91'}>
 <text x="182" y="35" fontSize="26" fontWeight="700" textAnchor="middle" fill={WHITE}>Verify at client</text>
 {['Certificate trust','Hostname','Signature'].map((name,i)=>{const checked=i===2?f>=j+18:isVerified;return <g key={name}><circle cx="29" cy={66+i*38} r="10" fill={checked?GREEN:'#355466'}/>{checked&&<Mark x={29} y={66+i*38} color="#123341"/>}<text x="51" y={74+i*38} fontSize="24" fontWeight="600" fill={WHITE}>{name}</text>{!checked&&<text x="335" y={74+i*38} textAnchor="end" fontSize="21" fill={MUTED}>…</text>}</g>})}
 </Panel>
 <Rail d="M435 790 H353" f={f} color={isVerified?GREEN:AMBER} active={valid}/>
 <path d="M367 781 L353 790 L367 799" fill="none" stroke={isVerified?GREEN:AMBER} strokeWidth="4.5"/>
 <g opacity={signing}>
 <Panel x={1454} y={748} w={385} h={132} accent={AMBER}><Key x={54} y={59}/><text x="210" y="40" fontSize="26" fontWeight="650" textAnchor="middle" fill={OR}>Private signing key</text><text x="210" y="74" fontSize="22" fontWeight="550" textAnchor="middle" fill={MUTED}>Stays inside bank</text><text x="210" y="107" fontSize="21" textAnchor="middle" fill={WHITE}>{f>=h+18?'Signature created':'Signing data …'}</text></Panel>
 </g>
 <g opacity={proof}>
 <Rail d="M1454 785 H799" f={f} color={isVerified?GREEN:VI} active={proofActive}/>
 <path d="M813 775 L799 785 L813 795" fill="none" stroke={isVerified?GREEN:VI} strokeWidth="5"/>
 <Certificate x={1014} y={672} valid={isVerified}/>
 <Panel x={1014} y={812} w={220} h={70} accent={VI}><text x="110" y="29" fontSize="22" textAnchor="middle" fill={WHITE} fontWeight="650">Digital signature</text><text x="110" y="54" fontSize="19" textAnchor="middle" fill={VI}>Proof of possession</text></Panel>
 <g transform={`translate(${1373-485*(((f-j)%90+90)%90/90)} 785)`}><rect x="-65" y="-21" width="130" height="42" rx="10" fill="#1B3B4D" stroke={isVerified?GREEN:VI} strokeWidth="1.8"/><text y="7" fontSize="19" fontWeight="650" fill={WHITE} textAnchor="middle">Public proof</text></g>
 <text x="1310" y="729" fontSize="23" fill={MUTED} textAnchor="middle">Public key</text>
 </g>
 </g>
 <g opacity={Math.max(encryptionFocus*.8,authFocus)}>
 <rect x="72" y="943" width="1775" height="70" rx="16" fill="#0B2130" stroke={authFocus>.5?GREEN:CY} strokeWidth="1.8"/>
 <text x="960" y="988" textAnchor="middle" fill={WHITE} fontSize="35" fontWeight="650">{authFocus>.5?'Encrypted data + verified identity = two different protections':'Encryption protects the conversation'}</text>
 </g>
 </svg>
 </div>
 {seamOpacity>0&&<Img src={p.previousLastFrameDataUri} style={{position:'absolute',inset:0,width:1920,height:1080,opacity:seamOpacity,objectFit:'cover'}}/>}
 </AbsoluteFill>
};
