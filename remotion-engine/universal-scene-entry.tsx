import React from 'react';
import {AbsoluteFill,Composition,registerRoot,useCurrentFrame,useVideoConfig} from 'remotion';
import {validateUniversalGraph} from './universal-scene-graph.mjs';
import {projectUniversalFrame} from './universal-scene-projection.mjs';
import {Ep003DatabaseSourceAdapter} from './src/universal/Ep003DatabaseSourceAdapter';

const assetId='ep003-user-database@source-v1',assetSha='a599dccc2a46a155db2bd839d86b1dac9444fdb4';
type Props={graph:unknown;cues:{id:string;startFrame:number;endFrame:number}[]};
type Visual={id:string;kind:string;properties:Record<string,any>;matrix:number[];opacity:number;width:number;height:number};
type Connection={id:string;properties:Record<string,any>;start:number[];end:number[];point:number[];opacity:number};
type Projection={visual:Visual[];connections:Connection[];cameraMatrix:number[]};
const validate=(props:Props)=>{
 const graph=validateUniversalGraph(props.graph,(a:{id:string;blobSha:string})=>a.id===assetId&&a.blobSha===assetSha);
 // This isolated candidate bundle is not a trusted production approval registry.
 projectUniversalFrame(graph,0,props.cues,assetId,assetSha);
 return graph;
};
function Scene(props:Props){
 const frame=useCurrentFrame(),config=useVideoConfig(),graph=validate(props);
 if(config.durationInFrames!==graph.frames||config.width!==1920||config.height!==1080||config.fps!==30)throw Error('UNIVERSAL_PREVIEW_TIMING_MISMATCH');
 const model=projectUniversalFrame(graph,frame,props.cues,assetId,assetSha) as Projection;
 const transform=(m:number[])=>'matrix('+m.join(',')+')';
 return <AbsoluteFill style={{background:'radial-gradient(ellipse at 50% 30%, #132842, #050b18 74%)',overflow:'hidden'}}>
  <AbsoluteFill style={{transform:transform(model.cameraMatrix),transformOrigin:'0 0'}}>
   <svg width="1920" height="1080" style={{position:'absolute',overflow:'visible'}}>
    {model.connections.map(c=>{
      const p=c.properties,color=p.color??'#68E5FF',width=p.width??3;
      return <g key={c.id} opacity={c.opacity}>
       <defs><marker id={'arrow-'+c.id} markerWidth="7" markerHeight="7" refX="6" refY="3" orient="auto"><path d="M0 0 L6 3 L0 6Z" fill={color}/></marker></defs>
       <line x1={c.start[0]} y1={c.start[1]} x2={c.end[0]} y2={c.end[1]} stroke={color} strokeWidth={width} markerEnd={'url(#arrow-'+c.id+')'}/>
       {p.packet&&p.packet!=='none'&&<g><circle cx={c.point[0]} cy={c.point[1]} r={8} fill={p.packet==='response'?'#73FFD0':p.packet==='proof'?'#DABEFF':color}/><text x={c.point[0]} y={c.point[1]-18} textAnchor="middle" fill="#F5FCFF" fontSize="18">{p.label??p.packet.toUpperCase()}</text></g>}
       {(!p.packet||p.packet==='none')&&p.label&&<text x={(c.start[0]+c.end[0])/2} y={(c.start[1]+c.end[1])/2-14} textAnchor="middle" fill="#F5FCFF" fontSize="18">{p.label}</text>}
      </g>;
    })}
   </svg>
   {model.visual.map(n=>{
    const p=n.properties;
    const bg=p.gradient?'linear-gradient(145deg,'+p.gradient.join(',')+')':p.secondaryColor?'linear-gradient(145deg,'+(p.color??'#132C48')+','+p.secondaryColor+')':p.color??'#132C48';
    return <div key={n.id} style={{position:'absolute',left:0,top:0,transform:transform(n.matrix)+' translate(-50%,-50%)',transformOrigin:'0 0',width:n.width,height:n.height,opacity:n.opacity}}>
      {n.kind==='asset'?<Ep003DatabaseSourceAdapter frame={frame} width={n.width} height={n.height}/>:<div style={{width:'100%',height:'100%',boxSizing:'border-box',display:'flex',alignItems:'center',justifyContent:p.alignment==='left'?'flex-start':p.alignment==='right'?'flex-end':'center',textAlign:p.alignment??'center',whiteSpace:'pre-wrap',overflowWrap:'anywhere',padding:14,fontFamily:p.fontFamily??'Inter',fontWeight:p.fontWeight??700,fontSize:p.fontSize??30,color:n.kind==='text'?(p.color??'#F5FCFF'):'#F5FCFF',background:n.kind==='container'?bg:'transparent',border:n.kind==='container'?'2px solid #547FA5':undefined,borderRadius:18,boxShadow:n.kind==='container'?'0 0 24px #102f55, inset 0 1px 0 #ffffff20':undefined}}>{p.text??''}</div>}
    </div>;
   })}
  </AbsoluteFill>
 </AbsoluteFill>;
}
const fixture={version:'11111111-1111-4111-8111-111111111111',shot:'22222222-2222-4222-8222-222222222222',voiceSha256:'a'.repeat(64),frames:120,cueIds:[],nodes:[
 {id:'card',kind:'container',properties:{x:470,y:540,width:350,height:180,text:'Request',color:'#123456',secondaryColor:'#443377'}},
 {id:'db',kind:'asset',asset:{id:assetId,blobSha:assetSha},properties:{x:1450,y:540}},
 {id:'request',kind:'connector',properties:{from:'card',to:'db',packet:'request',speed:1}}
]};
registerRoot(()=> <Composition id="Universal-Scene-Candidate-V1" component={Scene} fps={30} width={1920} height={1080} durationInFrames={120} defaultProps={{graph:fixture,cues:[]}}
 calculateMetadata={({props})=>({durationInFrames:validate(props).frames})}/>);
