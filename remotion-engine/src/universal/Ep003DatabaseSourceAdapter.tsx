import React from 'react';
import {AT_FONT} from '../components/architectural-thinking/ATVisualPrimitives';
import {SHOT02_NODES} from '../episodes/ep002/Shot02PremiumLayout';
import {shot04StatusPalette} from '../episodes/ep002/Shot04VisualContract';
import {shot07Ease} from '../episodes/ep002/Shot07VisualContract';

// Source-derived adapter for isolated candidate verification only; not an asset approval.
// Exact historical SHOT04 predecessor phase from EP003_SHOT04_PREDECESSOR.previousWorldLastFrame.
export const EP003_DATABASE_WORLD_START=17933+3080-1;
// The original EP002/EP003 component and all historical compositions remain untouched.
const WHITE='#F5FCFF';
const MINT=shot04StatusPalette.healthy,RED=shot04StatusPalette.overloaded;
const node=(name:keyof typeof SHOT02_NODES)=>{
  const n=SHOT02_NODES[name];
  return {position:'absolute' as const,left:n.x-n.width/2,top:n.y,
    width:n.width,height:n.height,boxSizing:'border-box' as const};
};
const box=(border:string,glow:string)=>({
  border:'2px solid '+border,borderRadius:19,
  background:'linear-gradient(145deg,rgba(8,32,53,.99),rgba(3,15,30,.998))',
  boxShadow:'0 0 24px '+glow+',inset 0 1px 0 rgba(255,255,255,.09)',
  boxSizing:'border-box' as const,
});
const clamp=(n:number)=>Math.max(0,Math.min(1,n));
export const Ep003DatabaseSourceAdapter:React.FC<{frame:number;width:number;height:number}>=({frame,width,height})=>{
  // Preserve the locked SHOT04 state and phase; graph frame is local to this object.
  const dbStress=.2,recovery=1,dbPulseStart=0,worldFrame=EP003_DATABASE_WORLD_START+frame;
  const dbPulseAge=Math.max(0,worldFrame-dbPulseStart);
  const dbWave=dbPulseStart>=0
    ?shot07Ease(worldFrame,dbPulseStart,14)*(.42+.58*Math.sin(dbPulseAge*.088)**2)
        *(1-.72*recovery)
    : .33;
  const dbGlow=.12+.36*clamp(dbStress)+.46*dbWave;
  const n=SHOT02_NODES.database;
  return <div style={{position:'relative',width,height}}>
    <div style={{position:'absolute',width:n.width,height:n.height,
        transformOrigin:'0 0',transform:'scale('+width/n.width+','+height/n.height+')'}}>
      <div style={{position:'absolute',left:-(n.x-n.width/2),top:-n.y,width:1920,height:1080}}>
{/* SOURCE_BLOCK_BEGIN */}
    <div style={{...node('database'),...box(RED,
      'rgba(243,91,77,'+dbGlow.toFixed(3)+')'),
      borderWidth:3+2*dbWave,zIndex:10,fontFamily:AT_FONT,
      boxShadow:'0 0 '+(24+32*dbWave)+'px rgba(243,91,77,'+dbGlow.toFixed(3)+
        '),0 0 '+(12+35*dbWave)+'px rgba(255,126,76,'+
        (.10+.24*dbWave).toFixed(3)+'),inset 0 1px 0 rgba(255,255,255,.09)',
      transform:'scale('+(1+.018*dbWave)+')',
      background:'linear-gradient(150deg,rgba(9,26,44,.99),rgba(57,24,31,.99))'}}>
      <div style={{marginTop:24,textAlign:'center',fontWeight:880,
        fontSize:26,color:WHITE}}>User Database</div>
      <svg width="90" height="91" viewBox="0 0 90 90"
        style={{display:'block',margin:'18px auto 0',overflow:'visible',
          filter:'drop-shadow(0 0 '+(7+25*dbWave)+'px '+RED+')'}}>
        <ellipse cx="45" cy="17" rx="29" ry="11" fill="none" stroke={RED} strokeWidth="4"/>
        <path d="M16 17V65Q45 83 74 65V17M16 40Q45 58 74 40"
          fill="none" stroke={RED} strokeWidth="4"/>
        <ellipse cx="45" cy="65" rx="29" ry="11" fill="none" stroke={RED} strokeWidth="4"/>
      </svg>
      <div style={{margin:'15px 13px 0',height:40,border:'1.7px solid '+RED,
        borderRadius:9,display:'flex',alignItems:'center',justifyContent:'center',
        fontSize:15,fontWeight:880,color:'#FFE4D8',
        background:'rgba(6,25,43,.79)'}}>SATURATED · RUNNING</div>
      <div style={{position:'absolute',bottom:9,left:0,right:0,
        textAlign:'center',fontSize:12,fontWeight:780,color:MINT}}>
        ● STILL COMPLETING
      </div>
    </div>
{/* SOURCE_BLOCK_END */}
      </div>
    </div>
  </div>;
};
