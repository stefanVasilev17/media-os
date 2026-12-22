import {spawn} from 'node:child_process';
import {readFile,lstat,realpath} from 'node:fs/promises';
import {resolve,relative,sep,extname} from 'node:path';

export const OFFLINE_ORIGIN='https://mediaos.invalid';
const types={'.html':'text/html; charset=utf-8','.js':'application/javascript','.mjs':'application/javascript','.css':'text/css','.json':'application/json','.png':'image/png','.jpg':'image/jpeg','.jpeg':'image/jpeg','.webp':'image/webp','.woff':'font/woff','.woff2':'font/woff2','.ttf':'font/ttf','.wasm':'application/wasm','.glb':'model/gltf-binary','.gltf':'model/gltf+json','.bin':'application/octet-stream','.ico':'image/x-icon'};
const MAX_FILE=64*1024*1024;
export function bundleRequestPath(url,method) {
  if(method!=='GET'||typeof url!=='string'||url.length>4096)return null;
  try {
    const u=new URL(url);
    if(u.origin!==OFFLINE_ORIGIN||u.username||u.password||u.search||u.hash)return null;
    const pathname=decodeURIComponent(u.pathname);
    if(/[\\\x00-\x1f]/.test(pathname)||pathname.includes('%')||pathname.split('/').some(s=>s==='.'||s==='..'))return null;
    return pathname==='/'?'index.html':pathname.slice(1);
  }catch{return null;}
}
// This adapter is for trusted smoke fixtures only. A model candidate must not
// control the broker, browser command, snapshot root or runtime flags.
export async function readBundleAsset(root,url,method) {
  const name=bundleRequestPath(url,method);
  if(!name)return null;
  const base=await realpath(root),p=resolve(base,name),rel=relative(base,p);
  if(!rel||rel==='..'||rel.startsWith('..'+sep))return null;
  let current=base;
  try {
    for(const segment of rel.split(sep)){current=resolve(current,segment);if((await lstat(current)).isSymbolicLink())return null;}
    const stat=await lstat(p),type=types[extname(p).toLowerCase()];
    if(!stat.isFile()||!type||stat.size>MAX_FILE)return null;
    const bytes=await readFile(p);
    if(bytes.length!==stat.size||bytes.length>MAX_FILE)return null;
    return {type,bytes};
  }catch{return null;}
}
export class CdpPipe {
  constructor(child,{timeout=12000,maxMessage=96*1024*1024}={}) {
    this.child=child;this.timeout=timeout;this.maxMessage=maxMessage;this.id=0;this.pending=new Map();this.buffer=Buffer.alloc(0);this.handlers=new Map();
    child.stdio[4].on('data',chunk=>{
      this.buffer=Buffer.concat([this.buffer,chunk]);
      if(this.buffer.length>this.maxMessage){this.fail(new Error('CDP message too large'));return;}
      let i;while((i=this.buffer.indexOf(0))>=0){
        const raw=this.buffer.subarray(0,i);this.buffer=this.buffer.subarray(i+1);
        let m;try{m=JSON.parse(raw.toString('utf8'));}catch{this.fail(new Error('Invalid CDP message'));return;}
        if(m.id){const p=this.pending.get(m.id);if(!p)continue;this.pending.delete(m.id);clearTimeout(p.timer);m.error?p.reject(new Error('CDP command failed: '+p.method)):p.resolve(m.result);}
        else if(m.method){const handler=this.handlers.get(m.method);if(handler)Promise.resolve(handler(m)).catch(e=>this.fail(e));}
      }
    });
    child.on('error',e=>this.fail(new Error('Browser spawn failed: '+(e.code??'UNKNOWN'))));
    child.on('exit',()=>this.fail(new Error('Browser exited')));
    child.stdio[3].on('error',()=>this.fail(new Error('CDP input closed')));
    child.stdio[4].on('error',()=>this.fail(new Error('CDP output closed')));
  }
  fail(e){if(this.failed)return;this.failed=e;for(const p of this.pending.values()){clearTimeout(p.timer);p.reject(e);}this.pending.clear();try{process.kill(-this.child.pid,'SIGKILL');}catch{}}
  command(method,params={},sessionId){
    if(this.failed)return Promise.reject(this.failed);
    const id=++this.id;
    return new Promise((resolve,reject)=>{
      const timer=setTimeout(()=>this.fail(new Error('CDP timeout: '+method)),this.timeout);
      this.pending.set(id,{resolve,reject,timer,method});
      this.child.stdio[3].write(JSON.stringify({id,method,params,...(sessionId?{sessionId}:{})})+'\0');
    });
  }
}
export async function withOfflineBundle({command,args,env,job,root}, action) {
  const child=spawn(command,args,{cwd:job,env,detached:true,stdio:['ignore','ignore','pipe','pipe','pipe']});
  let stderr=''; child.stderr.on('data',b=>{if(stderr.length<4096)stderr+=b.toString('utf8').slice(0,4096-stderr.length);});
  const pipe=new CdpPipe(child);
  let count=0,totalBytes=0,errors=0;
  try {
    const {targetId}=await pipe.command('Target.createTarget',{url:'about:blank'});
    const {sessionId}=await pipe.command('Target.attachToTarget',{targetId,flatten:true});
    const call=(method,params)=>pipe.command(method,params,sessionId);
    pipe.handlers.set('Fetch.requestPaused',async m=>{
      if(m.sessionId!==sessionId)throw new Error('Unexpected CDP session');
      const {requestId,request}=m.params;
      if(++count>2000)throw new Error('Offline request limit exceeded');
      const asset=await readBundleAsset(root,request.url,request.method);
      if(count<=8)console.log('OFFLINE_ASSET '+(bundleRequestPath(request.url,request.method)??'DENIED')+' '+(asset?'OK':'MISSING'));
      if(!asset)return call('Fetch.failRequest',{requestId,errorReason:'BlockedByClient'});
      totalBytes+=asset.bytes.length;if(totalBytes>256*1024*1024)throw new Error('Offline byte limit exceeded');
      await call('Fetch.fulfillRequest',{requestId,responseCode:200,responseHeaders:[{name:'Content-Type',value:asset.type},{name:'Cache-Control',value:'no-store'}],body:asset.bytes.toString('base64')});
    });
    pipe.handlers.set('Runtime.exceptionThrown',m=>{if(errors++<4)console.log('TRUSTED_BUNDLE_EXCEPTION '+String(m.params.exceptionDetails.exception?.description??m.params.exceptionDetails.text).slice(0,320).replace(/\n/g,' '));});
    await call('Page.enable',{});await call('Runtime.enable',{});
    await call('Fetch.enable',{patterns:[{urlPattern:'*',requestStage:'Request'}]});
    return await action(call);
  }catch(e){if(stderr)console.error('TRUSTED_CHROMIUM_DIAGNOSTIC '+stderr.split('\n').filter(Boolean).slice(0,5).map(x=>x.slice(0,240)).join(' | '));throw e;
  }finally{
    try{process.kill(-child.pid,'SIGKILL');}catch{}
    pipe.fail(new Error('Diagnostic finished'));
  }
}
