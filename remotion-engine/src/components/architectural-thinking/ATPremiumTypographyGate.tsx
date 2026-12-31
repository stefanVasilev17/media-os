import React,{useEffect,useState} from 'react';
import {cancelRender,continueRender,delayRender} from 'remotion';
// Pinned package, bundled locally by webpack; never request a remote font at render time.
import '@fontsource-variable/manrope';
import {AT_PREMIUM_FONT} from './ATPremiumGlassV1';
/** onReady lets a scene draw canvas text only after the exact typeface is loaded. */
export function ATPremiumTypographyGate({onReady}:{onReady?:()=>void}={}){
 const [handle]=useState(()=>delayRender('Load the exact premium Manrope typeface'));
 useEffect(()=>{
  let active=true;
  const load=async()=>{
   const faces=await Promise.all([600,720,800].map(w=>document.fonts.load(w+' 48px "'+AT_PREMIUM_FONT+'"','How the terminal trusts a chip')));
   if(faces.some(group=>group.length===0||group.some(face=>face.status!=='loaded')))throw Error('AT_PREMIUM_LOCAL_FONT_NOT_LOADED');
   if(active){onReady?.();continueRender(handle);}
  };
  void load().catch(error=>{if(active)cancelRender(error instanceof Error?error:new Error(String(error)));});
  return()=>{active=false;};
 },[handle,onReady]);
 return <span aria-hidden="true" style={{position:'absolute',width:1,height:1,overflow:'hidden',opacity:0,fontFamily:AT_PREMIUM_FONT}}>Architectural Thinking</span>;
}
