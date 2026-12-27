import React,{useLayoutEffect,useMemo} from 'react';
import {ThreeCanvas} from '@remotion/three';
import {useThree} from '@react-three/fiber';
import {Matrix4,Vector3,OrthographicCamera} from 'three';
import {AssetV4,StudioLighting} from '../components/architectural-thinking/ATPremiumPaymentAssetsV4';
import {ASSET_CATALOG} from '../cinematic-v4/catalog';
import type {ModelId,Vec} from '../cinematic-v4/geometry';
import {AbsoluteFill,useCurrentFrame,useVideoConfig} from 'remotion';
import {validateUniversalGraph} from '../../universal-scene-graph.mjs';
import {projectUniversalFrame} from '../../universal-scene-projection.mjs';
import {Ep003DatabaseSourceAdapter} from './Ep003DatabaseSourceAdapter';
import {ATSemanticPill} from '../components/architectural-thinking/ATVisualPrimitives';
import {ATPrimaryNode} from '../components/architectural-thinking/ATArchitecturePrimitivesLegacyV1';
import {SEMANTIC_PILL,PRIMARY_NODE,approvedAsset,approvedFlatProfiles} from '../../universal-scene-assets.mjs';

const assetId='ep003-user-database@source-v1',assetSha='a599dccc2a46a155db2bd839d86b1dac9444fdb4';
// Isolated source-pinned candidates only. This list is NOT the production approval registry.
const nativeSha='9ecc88a98954d9442e7cba3fcac25bb71624ec92';
const nativeIds=['enterprise-server@4','network-gateway@4','database@1','payment-card@1','payment-terminal@1','credential-vault@1'] as const satisfies readonly ModelId[];
const profiles=Object.fromEntries(nativeIds.map(id=>[id,{blobSha:nativeSha,ports:ASSET_CATALOG[id][4]}]));
const trustedCandidate=(a:{id:string;blobSha:string})=>a.id===assetId&&a.blobSha===assetSha||Object.prototype.hasOwnProperty.call(profiles,a.id)&&profiles[a.id].blobSha===a.blobSha;
export type UniversalVisualProps={graph:unknown;cues:{id:string;startFrame:number;endFrame:number}[];candidateAssets?:boolean};
type Visual={id:string;kind:string;assetId?:string;properties:Record<string,any>;matrix:number[];opacity:number;width:number;height:number};
type Connection={id:string;properties:Record<string,any>;start:number[];end:number[];point:number[];opacity:number};
type CameraPose={position:Vec;right:Vec;up:Vec;back:Vec;zoom:number};
type NativePose={id:string;assetId:ModelId;position:Vec;rotation:Vec;scale:number;phase:number};
type Projection={visual:Visual[];native3d:NativePose[];connections:Connection[];cameraMatrix:number[];camera:CameraPose};
function CameraRig({pose}:{pose:CameraPose}){
 const {camera,invalidate}=useThree();
 useLayoutEffect(()=>{
  const c=camera as OrthographicCamera;
  c.position.set(...pose.position);
  c.quaternion.setFromRotationMatrix(new Matrix4().makeBasis(new Vector3(...pose.right),new Vector3(...pose.up),new Vector3(...pose.back)));
  c.left=-960;c.right=960;c.top=540;c.bottom=-540;c.zoom=100*pose.zoom;c.near=.1;c.far=100;
  c.updateProjectionMatrix();c.updateMatrixWorld(true);invalidate();
 },[camera,invalidate,pose]);
 return null;
}
export const validateUniversalVisual=(props:UniversalVisualProps)=>{
 const graph=validateUniversalGraph(props.graph,a=>approvedAsset(a)||(props.candidateAssets===true&&trustedCandidate(a)));
 // This isolated candidate bundle is not a trusted production approval registry.
 projectUniversalFrame(graph,0,props.cues,assetId,assetSha,profiles,approvedFlatProfiles);
 return graph;
};
export function UniversalSceneVisual(props:UniversalVisualProps){
 const frame=useCurrentFrame(),config=useVideoConfig();
 const graph=useMemo(()=>validateUniversalVisual(props),[props.graph,props.cues,props.candidateAssets]);
 if(config.durationInFrames!==graph.frames||config.width!==1920||config.height!==1080||config.fps!==30)throw Error('UNIVERSAL_PREVIEW_TIMING_MISMATCH');
 const model=projectUniversalFrame(graph,frame,props.cues,assetId,assetSha,profiles,approvedFlatProfiles) as Projection;
 const transform=(m:number[])=>'matrix('+m.join(',')+')';
 return <AbsoluteFill style={{background:'radial-gradient(ellipse at 50% 30%, #132842, #050b18 74%)',overflow:'hidden'}}>
  {model.native3d.length>0&&<ThreeCanvas width={1920} height={1080} orthographic camera={{position:[0,0,20],zoom:100,near:.1,far:100}} style={{backgroundColor:'transparent'}} gl={{alpha:true,antialias:true}}>
   <CameraRig pose={model.camera}/><StudioLighting/>
   {model.native3d.map(n=><AssetV4 key={n.id} id={n.assetId} position={n.position} rotation={n.rotation} scale={n.scale} phase={n.phase}/>)}
  </ThreeCanvas>}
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
  <AbsoluteFill style={{transform:transform(model.cameraMatrix),transformOrigin:'0 0'}}>
   {model.visual.map(n=>{
    const p=n.properties;
    const bg=p.gradient?'linear-gradient(145deg,'+p.gradient.join(',')+')':p.secondaryColor?'linear-gradient(145deg,'+(p.color??'#132C48')+','+p.secondaryColor+')':p.color??'#132C48';
    return <div key={n.id} style={{position:'absolute',left:0,top:0,transform:transform(n.matrix)+' translate(-50%,-50%)',transformOrigin:'0 0',width:n.width,height:n.height,opacity:n.opacity}}>
      {n.kind==='asset'?(n.assetId===SEMANTIC_PILL.id?<div style={{width:182,height:52,transformOrigin:'0 0',transform:`scale(${n.width/182},${n.height/52})`}}><ATSemanticPill label={p.label} activity={p.activity??0} frame={frame} activationStart={p.startFrame??0} activationEnd={p.endFrame??graph.frames-1}/></div>:n.assetId===PRIMARY_NODE.id?<div style={{position:'relative',width:828,height:688,transformOrigin:'0 0',transform:`scale(${n.width/828},${n.height/688})`}}><ATPrimaryNode title={p.label} reveal={1} active={p.activity??0} left={414} top={0} width={820} height={680}/></div>:<Ep003DatabaseSourceAdapter frame={frame-(p.startFrame??0)} width={n.width} height={n.height}/>):<div style={{width:'100%',height:'100%',boxSizing:'border-box',display:'flex',alignItems:'center',justifyContent:p.alignment==='left'?'flex-start':p.alignment==='right'?'flex-end':'center',textAlign:p.alignment??'center',whiteSpace:'pre-wrap',overflowWrap:'anywhere',padding:14,fontFamily:p.fontFamily??'Inter',fontWeight:p.fontWeight??700,fontSize:p.fontSize??30,color:n.kind==='text'?(p.color??'#F5FCFF'):'#F5FCFF',background:n.kind==='container'?bg:'transparent',border:n.kind==='container'?'2px solid #547FA5':undefined,borderRadius:18,boxShadow:n.kind==='container'?'0 0 24px #102f55, inset 0 1px 0 #ffffff20':undefined}}>{p.text??''}</div>}
    </div>;
   })}
  </AbsoluteFill>
 </AbsoluteFill>;
}
