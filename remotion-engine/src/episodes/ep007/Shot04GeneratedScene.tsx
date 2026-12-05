
import React from 'react';
import {AbsoluteFill,Img,useCurrentFrame,useVideoConfig} from 'remotion';
import {AT_FONT} from '../../components/architectural-thinking/ATVisualPrimitives';
export const EP007_SHOT04_COMPOSITION='EP007-SHOT04-RSA-MATH-V1-VISUAL';
export const EP007_SOURCE_SHA='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104';
export const EP007_SHOT04_PREVIOUS_SOURCE='fd23437de4d2c0acaf7823c0062ee03f1ceb0f22';
const IDS=['S04_B01','S04_B02','S04_B03','S04_B04','S04_B05','S04_B06','S04_B07','S04_B08','S04_B09'];
type Props={durationInFrames:number;cueFrames:Record<string,number>;previewOnly:boolean;directorCpuApproved?:boolean;voiceTakeId?:string;expectedSourceCommit?:string;sourceSha256?:string;episodeKey?:string;shotKey?:string;previousRenderId?:string;previousSourceCommit?:string;previousVideoSha256?:string;previousFrameCount?:number;previousLastEncodedFrame?:number;previousLastFrameDataUri?:string};
const UUID=/^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$/;
const SHA=/^[a-f0-9]{64}$/;
const CY='#3BD7CF',OR='#F49A44',WHITE='#F2F7F9',INK='#092235',GREEN='#4DD7AE';
const clamp=(v:number)=>Math.max(0,Math.min(1,v));
const smooth=(v:number)=>{const a=clamp(v);return a*a*(3-2*a)};
function Label({x,y,w,text,color=OR,opacity=1,scale=1}:{x:number;y:number;w:number;text:string;color?:string;opacity?:number;scale?:number}){
 return <g transform={`translate(${x} ${y}) scale(${scale})`} opacity={opacity}><rect x={-w/2} y="-23" width={w} height="46" rx="9" fill="#122636" stroke={color} strokeWidth="1.7"/><text y="8" textAnchor="middle" fill={color} fontSize="26" fontWeight="680">{text}</text></g>
}
function NumberCard({x,y,w,h,title,value,accent=CY,opacity=1,active=0,large=false}:{x:number;y:number;w:number;h:number;title:string;value:string;accent?:string;opacity?:number;active?:number;large?:boolean}){
 return <g transform={`translate(${x} ${y+12*(1-opacity)})`} opacity={opacity}>
 <rect x="4" y="12" width={w} height={h} rx="29" fill="#061622" opacity=".65"/>
 <rect width={w} height={h} rx="29" fill="url(#paper)" stroke={accent} strokeWidth={2+active*2}/>
 <path d={`M0 29 Q0 0 29 0 H${w-29} Q${w} 0 ${w} 29 V74 H0Z`} fill={accent===OR?'url(#orangeHead)':'url(#navyHead)'}/>
 <path d={`M22 7 H${w-22}`} stroke="#F0FFFF" strokeWidth="1.2" opacity=".32"/>
 <text x={w/2} y="48" fontSize="34" fontWeight="700" fill={WHITE} textAnchor="middle">{title}</text>
 <text x={w/2} y={74+(h-74)*.69} fontSize={large?58:value.length>4?52:126} fontWeight="750" fill={INK} textAnchor="middle">{value}</text>
 </g>
}
function Port({x,y,color=CY}:{x:number;y:number;color?:string}){return <g><circle cx={x} cy={y} r="12" fill="#0C3040" stroke={color} strokeWidth="3"/><circle cx={x} cy={y} r="5" fill="#D6F8F3"/></g>}
function Track({d,f,active,reverse=false,color=CY,opacity=1}:{d:string;f:number;active:number;reverse?:boolean;color?:string;opacity?:number}){
 return <g opacity={opacity}><path d={d} transform="translate(0 5)" fill="none" stroke="#031520" strokeWidth="12" strokeLinecap="round"/><path d={d} fill="none" stroke="#567C89" strokeWidth="10" strokeLinecap="round"/><path d={d} fill="none" stroke={color} strokeWidth="6" strokeLinecap="round" opacity={.32+.68*active}/><path d={d} fill="none" stroke="#E4FFFA" strokeWidth="3" strokeDasharray="9 44" strokeDashoffset={(reverse?1:-1)*f*2.7} strokeLinecap="round" opacity={active*.8}/></g>
}
function ValueNote({x,y,w,hard,opacity,text1,text2}:{x:number;y:number;w:number;hard:boolean;opacity:number;text1:string;text2:string}){
 const color=hard?OR:GREEN;
 return <g transform={`translate(${x} ${y+9*(1-opacity)})`} opacity={opacity}><rect width={w} height="137" rx="25" fill={hard?'url(#hardNote)':'url(#easyNote)'} stroke={color} strokeWidth="1.7"/>
 <circle cx="78" cy="68" r="42" fill={color} opacity=".92"/>
 {hard?<g transform="translate(78 67)" stroke="#192635" strokeWidth="5" fill="none" strokeLinecap="round"><path d="M-12 -1 V-13 A12 12 0 0 1 12 -13 V-1"/><rect x="-19" y="-2" width="38" height="31" rx="5" fill="#192635"/><circle cy="10" r="3" fill={OR} stroke="none"/></g>:<path d="M56 67 L72 83 L99 52" stroke="#F0FFFA" strokeWidth="8" fill="none" strokeLinecap="round" strokeLinejoin="round"/>}
 <text x="140" y="52" fontSize="34" fontWeight="700" fill={WHITE}>{text1}</text><text x="140" y="96" fontSize="30" fill={WHITE}>{text2}</text></g>
}
export const Shot04GeneratedScene:React.FC<Props>=p=>{
 const f=useCurrentFrame(),v=useVideoConfig(),n=p.durationInFrames,c=p.cueFrames;
 if(v.width!==1920||v.height!==1080||v.fps!==30||v.durationInFrames!==n||!Number.isSafeInteger(n)||n<600||n>9000||p.previewOnly!==false||p.directorCpuApproved!==true||p.sourceSha256!==EP007_SOURCE_SHA||p.episodeKey!=='EP007'||p.shotKey!=='SHOT04'||!/^[a-f0-9]{40}$/.test(p.expectedSourceCommit??'')||!UUID.test(p.voiceTakeId??''))throw Error('EP007_SHOT04_EXACT_PRODUCTION_INPUT_REQUIRED');
 if(!c||Object.keys(c).length!==9||IDS.some((id,i)=>!Number.isSafeInteger(c[id])||c[id]<0||c[id]>=n||(i>0&&c[id]<=c[IDS[i-1]])))throw Error('EP007_SHOT04_REAL_CUE_CLOCK_REQUIRED');
 const prevFrames=p.previousFrameCount??0;
 if(!UUID.test(p.previousRenderId??'')||p.previousSourceCommit!==EP007_SHOT04_PREVIOUS_SOURCE||!Number.isSafeInteger(prevFrames)||prevFrames!==1539||p.previousLastEncodedFrame!==prevFrames-1||!SHA.test(p.previousVideoSha256??'')||!p.previousLastFrameDataUri?.startsWith('data:image/png;base64,'))throw Error('EP007_SHOT04_ACTUAL_LOCKED_PREDECESSOR_REQUIRED');




 const [a,b,d,e,g,h,j,k,l]=IDS.map(id=>c[id]);
 const rise=(at:number,len=20)=>smooth((f-at)/Math.max(1,len));
 const fade=(at:number,len=20)=>1-rise(at,len);
 const seam=Math.min(32,Math.max(12,a+9)),seamOpacity=1-smooth(f/seam);
 const qAt=b+Math.min(10,Math.max(1,d-b-1));
 const pVisible=rise(b,20),qVisible=rise(qAt,20);
 const architectureVisible=rise(8,24),opening=architectureVisible*fade(b,20);
 const pBody=Math.max(architectureVisible,pVisible),qBody=Math.max(architectureVisible,qVisible);
 const done=rise(d,16),forward=rise(d,10)*fade(g,18);
 const reverse=rise(g,18),resolved=rise(h,16),big=rise(j,24),factor=rise(k,20),end=rise(l,22);
 const reversed=reverse*(1-resolved);
 const small=resolved*(1-big);
 const activeInput=Math.min(1,rise(b,12)*fade(d,14)+rise(e,10)*fade(e+36,14));
 const activeOutput=Math.min(1,rise(d,8)*fade(d+38,12)+rise(e,8)*fade(e+36,14));
 const v1=big>.5?'?':reversed>.5?'?':f<b?'p':'17',v2=big>.5?'?':reversed>.5?'?':f<qAt?'q':'23';
 const motion=rise(0,25);
 const pulse=rise(g,8)*fade(h,12);
 const modulusValue=big>.5||f<d?'n':'391';
 return <AbsoluteFill style={{background:'radial-gradient(ellipse at 68% 7%,#244B5D 0%,#123443 48%,#071F30 100%)',fontFamily:AT_FONT,overflow:'hidden'}}>
 <svg width="1920" height="1080" viewBox="0 0 1920 1080">
 <defs>
 <linearGradient id="paper" x1="0" y1="0" x2="0" y2="1"><stop stopColor="#F4F7F6"/><stop offset="1" stopColor="#D0DBDC"/></linearGradient>
 <linearGradient id="navyHead" x1="0" y1="0" x2="0" y2="1"><stop stopColor="#163D50"/><stop offset="1" stopColor="#071D2D"/></linearGradient>
 <linearGradient id="orangeHead"><stop stopColor="#DE730C"/><stop offset="1" stopColor="#A84A0A"/></linearGradient>
 <linearGradient id="easyNote" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#145B61"/><stop offset="1" stopColor="#07323D"/></linearGradient>
 <linearGradient id="hardNote" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#75401D"/><stop offset="1" stopColor="#3B2924"/></linearGradient>
 </defs>
 <path d="M1590 0 H1920 V188Z" fill="#256875" opacity=".3"/><path d="M0 950 L232 1080 H0Z" fill="#236779" opacity=".26"/>
 <g opacity={motion}>
 <Label x={960} y={68} w={330} scale={1.65} text="RSA key mathematics" opacity={fade(b,16)}/>
 <Label x={960} y={68} w={280} scale={1.65} text="Small example" color={CY} opacity={pVisible*fade(j,18)}/>
 <Label x={960} y={68} w={320} scale={1.65} text="Integer factorization" opacity={factor}/>
 <g opacity={pBody}>
 <Track d="M485 285 H520 Q555 285 555 325 V410 Q555 440 590 440 H640" f={f} active={Math.min(1,activeInput+reversed+small*.35+opening*.48)} reverse={reversed>.5} color={reversed>.5||big>.5?OR:CY}/>
 <Track d="M485 600 H520 Q555 600 555 565 V505 Q555 480 590 480 H640" f={f} active={Math.min(1,activeInput+reversed+small*.35+opening*.48)} reverse={reversed>.5} color={reversed>.5||big>.5?OR:CY} opacity={qBody}/>
 <Track d="M1315 460 H1438" f={f} active={Math.min(1,activeOutput+pulse+big*.3+opening*.42)} reverse={reverse>.5} color={reverse>.5?OR:CY} opacity={Math.max(architectureVisible,done)}/>
 <Port x={620} y={440} color={reverse>.5?OR:CY}/><Port x={620} y={480} color={reverse>.5?OR:CY}/>
 <path d={reverse>.5?'M1358 448 L1343 460 L1358 472':'M1399 448 L1414 460 L1399 472'} stroke={reverse>.5?OR:CY} fill="none" strokeWidth="5" strokeLinecap="round" strokeLinejoin="round" opacity={Math.max(architectureVisible,done)}/>
 </g>
 <NumberCard x={85} y={150} w={400} h={240} title="Prime number (p)" value={v1} opacity={pBody} active={Math.max(activeInput,opening*.48)}/>
 <NumberCard x={85} y={465} w={400} h={240} title="Prime number (q)" value={v2} opacity={qBody} active={Math.max(activeInput,opening*.48)}/>
 <g transform="translate(640 278)" opacity={pBody}>
 <rect x="4" y="12" width="675" height="340" rx="30" fill="#071C27" opacity=".55"/>
 <rect width="675" height="340" rx="30" fill="url(#paper)" stroke="#8AC7D1" strokeWidth="2.4"/>
 <path d="M0 30 Q0 0 30 0 H645 Q675 0 675 30 V118 H0Z" fill="url(#navyHead)"/>
 <g transform="translate(64 59)" stroke={WHITE} strokeWidth="4" fill="none"><rect x="-21" y="-27" width="42" height="54" rx="6"/><path d="M-12 -16 H12"/>{[0,1,2,3,4,5].map(i=><circle key={i} cx={-10+i%3*10} cy={Math.floor(i/3)*11} r="2" fill={WHITE}/>)}</g>
 <path d="M112 35 V83" stroke="#668D9B" strokeWidth="2"/>
 <text x="390" y="73" fontWeight="700" fontSize="40" fill={WHITE} textAnchor="middle">{reverse>.5?'Find the original primes':'Multiply the primes'}</text>
 <g opacity={1-big}>
 <text x="229" y="243" fontSize="85" fill={INK} fontWeight="750" textAnchor="middle" opacity={Math.max(architectureVisible,qVisible)}>{reversed>.5?'? × ? =':f<qAt?'p × q =':'17 × 23 ='}</text>
 <g opacity={Math.max(architectureVisible,done)}><rect x="439" y="155" width="207" height="113" rx="23" fill="url(#orangeHead)"/><text x="542" y="235" textAnchor="middle" fontSize="88" fontWeight="750" fill={WHITE}>{f<d?'n':'391'}</text></g>
 </g>
 <g opacity={big}>
 <text x="337" y="166" fill={INK} fontSize="34" fontWeight="700" textAnchor="middle">Unknown prime factors</text>
 {Array.from({length:48},(_,i)=><rect key={i} x={53+i%12*48} y={188+Math.floor(i/12)*24} width="36" height="14" rx="3" fill={i===Math.floor(f/7)%48?OR:'#7898A3'} opacity={i===Math.floor(f/7)%48 ? .95 : .40}/>)}
 </g>
 <rect x="27" y="303" width={621*Math.max(0,forward*(1-reverse))} height="5" rx="2.5" fill={GREEN} opacity={1-big}/>
 </g>
 <NumberCard x={1438} y={300} w={390} h={292} title="Modulus (n)" value={modulusValue} accent={OR} opacity={Math.max(architectureVisible,done)} active={Math.max(activeOutput,opening*.42)} large={big>.5}/>
 <g opacity={big}><text x="1633" y="638" fontSize="26" fill={WHITE} textAnchor="middle" fontWeight="650">Hundreds of digits</text><path d="M1474 654 H1792" stroke={OR} opacity=".55" strokeWidth="2"/><text x="1633" y="687" fill="#A4C1CC" textAnchor="middle" fontSize="23" letterSpacing="3">… n = p × q …</text></g>
 <ValueNote x={162} y={802} w={760} hard={false} opacity={rise(e,20)} text1="Easy: Multiply two primes" text2="to get the modulus n."/>
 <ValueNote x={990} y={802} w={838} hard={true} opacity={reverse} text1={big>.5?'Hard at RSA scale':'Find the original primes'} text2={big>.5?'Recover the hidden factors of n.':resolved>.5?'Small example: 17 and 23.':'Given only the result 391.'}/>
 <g opacity={end}><text x="978" y="730" textAnchor="middle" fill={OR} fontSize="27" fontWeight="680">Hidden factors → private key</text><path d="M1440 716 H1828" stroke={OR} strokeWidth="2" opacity=".6"/><text x="1634" y="753" textAnchor="middle" fill={OR} fontSize="25" fontWeight="680">RSA security at scale</text></g>
 </g>
 </svg>
 {seamOpacity>0&&<Img src={p.previousLastFrameDataUri} style={{position:'absolute',inset:0,width:1920,height:1080,opacity:seamOpacity,objectFit:'cover'}}/>}
 </AbsoluteFill>
};
