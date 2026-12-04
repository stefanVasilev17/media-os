import React from 'react';

const clamp=(v:number)=>Math.max(0,Math.min(1,v));
const ease=(v:number)=>{const a=clamp(v);return a*a*(3-2*a);};

const StatusBar: React.FC = () => (
  <>
    <div style={{position:'absolute',left:34,top:22,fontSize:17,fontWeight:700,color:'#F7FAFF',letterSpacing:'-.02em'}}>9:41</div>
    <div style={{position:'absolute',right:31,top:23,display:'flex',alignItems:'center',gap:9}}>
      <div style={{display:'flex',alignItems:'flex-end',gap:2.5,height:14}}>{[5,8,11,14].map((h,i)=><div key={i} style={{width:3,height:h,borderRadius:2,background:i<3?'#F7FAFF':'rgba(247,250,255,.4)'}}/>)}</div>
      <svg width="18" height="14" viewBox="0 0 18 14"><path d="M2 5.4C6 2 12 2 16 5.4M5 8.3c2.4-2 5.6-2 8 0" fill="none" stroke="#F7FAFF" strokeWidth="1.7" strokeLinecap="round"/><circle cx="9" cy="11.5" r="1.2" fill="#F7FAFF"/></svg>
      <div style={{width:27,height:13,border:'1.4px solid rgba(247,250,255,.72)',borderRadius:4,padding:2,position:'relative'}}><div style={{height:'100%',width:'72%',background:'#F7FAFF',borderRadius:2}}/><div style={{position:'absolute',right:-3,top:4,width:2,height:5,borderRadius:1,background:'rgba(247,250,255,.72)'}}/></div>
    </div>
  </>
);


export function EP001IPhoneShell({frame,placement,children}:{frame:number;placement:React.CSSProperties;children:React.ReactNode}){
 const material=1,glassSheen=18+Math.sin(frame*.014)*3;
 return <div style={{...placement,overflow:'visible',isolation:'isolate',pointerEvents:'none'}}>
      <div style={{position:'absolute',left:-28,right:-28,top:-34,height:126,borderRadius:'50%',background:`radial-gradient(ellipse,rgba(123,198,255,${.12*material}) 0%,rgba(77,137,204,${.045*material}) 46%,transparent 72%)`,pointerEvents:'none'}}/>
      <div style={{position:'absolute',left:-6,top:147,width:6,height:66,borderRadius:'5px 0 0 5px',background:'linear-gradient(180deg,#B5C7D7,#334B62 47%,#8EA7BE)'}}/>
      <div style={{position:'absolute',left:-6,top:242,width:6,height:108,borderRadius:'5px 0 0 5px',background:'linear-gradient(180deg,#B5C7D7,#334B62 47%,#8EA7BE)'}}/>
      <div style={{position:'absolute',right:-6,top:202,width:6,height:142,borderRadius:'0 5px 5px 0',background:'linear-gradient(180deg,#B5C7D7,#334B62 47%,#8EA7BE)'}}/>
      <div style={{position:'absolute',inset:0,borderRadius:70,boxSizing:'border-box',padding:7,background:'linear-gradient(145deg,#DCE8F2 0%,#7893AA 9%,#1B2A39 24%,#060C12 47%,#2E4358 71%,#B4C8D8 91%,#E8F0F6 100%)',border:'1px solid rgba(226,241,252,.95)',boxShadow:`0 ${38+material*8}px ${76+material*10}px rgba(0,0,0,${.56+material*.06}),0 0 30px rgba(89,153,218,.13),inset 0 1px 0 rgba(255,255,255,.76),inset 0 -1px 0 rgba(0,0,0,.72)`}}>
        <div style={{position:'absolute',inset:4,borderRadius:67,border:'1px solid rgba(13,21,29,.94)',boxShadow:'inset 0 0 0 1px rgba(255,255,255,.10)',pointerEvents:'none'}}/>
        <div style={{position:'relative',width:'100%',height:'100%',boxSizing:'border-box',borderRadius:63,overflow:'hidden',background:'radial-gradient(circle at 50% 17%,#0A2036 0%,#061521 38%,#030911 100%)',border:'2px solid rgba(119,164,202,.42)',boxShadow:'inset 0 0 82px rgba(8,40,70,.27)'}}>
          <div style={{position:'absolute',width:620,height:620,left:-305,top:-165,borderRadius:'50%',border:'2px solid rgba(39,117,255,.35)',boxShadow:'0 0 42px rgba(26,91,255,.09)',transform:'rotate(-18deg)'}}/>
          <div style={{position:'absolute',width:570,height:570,right:-380,bottom:-190,borderRadius:'50%',border:'2px solid rgba(10,168,255,.47)',boxShadow:'0 0 42px rgba(20,126,255,.10)'}}/>
          <div style={{position:'absolute',inset:0,background:'linear-gradient(128deg,rgba(28,79,170,.13) 0%,transparent 31%,transparent 68%,rgba(0,127,217,.08) 100%)'}}/>
          <div style={{position:'absolute',left:`${glassSheen}%`,top:-120,width:148,height:1120,transform:'rotate(15deg)',background:`linear-gradient(90deg,transparent,rgba(220,241,255,${.055*material}),rgba(255,255,255,${.018*material}),transparent)`,pointerEvents:'none'}}/>
          <div style={{position:'absolute',inset:0,borderRadius:63,boxShadow:`inset 10px 0 24px rgba(148,211,255,${.025*material}),inset -12px 0 30px rgba(0,0,0,${.15+.08*material})`,pointerEvents:'none'}}/>
          <StatusBar/>
          <div style={{position:'absolute',left:'50%',top:14,width:116,height:34,transform:'translateX(-50%)',borderRadius:21,background:'#01050A',boxShadow:'0 3px 12px rgba(0,0,0,.58)'}}><div style={{position:'absolute',right:12,top:12,width:7,height:7,borderRadius:'50%',background:'#10213B',boxShadow:'0 0 4px rgba(61,107,190,.35)'}}/></div>

          <div style={{position:'absolute',inset:'65px 16px 31px',overflow:'hidden',borderRadius:37}}>{children}</div>
          <div style={{position:'absolute',bottom:11,left:'50%',width:142,height:7,transform:'translateX(-50%)',borderRadius:7,background:'rgba(231,242,255,.82)'}}/>
        </div>
      </div>
      <div style={{position:'absolute',left:'10%',right:'8%',bottom:-23,height:38,borderRadius:'50%',background:'radial-gradient(ellipse,rgba(40,183,255,.22),rgba(95,55,225,.08) 49%,transparent 75%)',transform:'rotateX(68deg)'}}/>
 </div>;
}

