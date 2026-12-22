import {spawnSync} from 'node:child_process';
import {chmodSync,chownSync,existsSync,mkdtempSync,mkdirSync,rmSync,writeFileSync} from 'node:fs';
import {tmpdir} from 'node:os';
import {join,resolve,dirname} from 'node:path';
import {withOfflineBundle,OFFLINE_ORIGIN} from './offline-cdp-bundle.mjs';
import {unixOnlyDiagnosticFilter} from './candidate-kernel-isolation-probe.mjs';

const sleep=ms=>new Promise(r=>setTimeout(r,ms));
const root=mkdtempSync(join(tmpdir(),'mediaos-offline-remotion-'));
chmodSync(root,0o755);
const job=join(root,'job');mkdirSync(job,{mode:0o700});chownSync(job,65534,65534);
const filter=join(root,'filter.bpf');writeFileSync(filter,unixOnlyDiagnosticFilter(),{mode:0o644});
const chrom=process.argv[2]||'/usr/lib/chromium/chromium', driver=dirname(chrom);
const bundle=process.argv[3]||'/app/remotion-engine/build-factory';
const R='read-file,read-dir,execute',W='read-file,read-dir,write-file,truncate,make-reg,make-dir,remove-file,remove-dir,refer,make-sock,make-sym';
const env={PATH:'/usr/local/bin:/usr/bin:/bin',HOME:job,TMPDIR:job,XDG_RUNTIME_DIR:job,OPENSSL_CONF:'/dev/null',LD_LIBRARY_PATH:driver,VK_ICD_FILENAMES:join(driver,'vk_swiftshader_icd.json')};
const args=['--reuid=65534','--regid=65534','--clear-groups','--no-new-privs','--','/bin/setpriv','--no-new-privs','--seccomp-filter',filter,'--landlock-access','fs:'+R+',write-file,truncate,make-reg,make-dir,remove-file,remove-dir,refer,make-sock,make-sym'];
for(const p of ['/usr','/bin','/lib','/lib64',driver])if(existsSync(p))args.push('--landlock-rule','path-beneath:'+R+':'+p);
for(const [p,r] of [['/etc/fonts','read-file,read-dir'],['/etc/passwd','read-file'],['/dev/null','read-file,write-file'],['/dev/urandom','read-file'],['/proc','read-dir'],['/proc/sys/fs/inotify/max_user_watches','read-file'],[job,W]])if(existsSync(p))args.push('--landlock-rule','path-beneath:'+r+':'+p);
const chromiumArgs=[...args,'--',chrom,'--headless','--no-sandbox','--remote-debugging-pipe','--use-gl=angle','--use-angle=swiftshader','--enable-unsafe-swiftshader','--disable-dev-shm-usage','--disable-breakpad','--disable-crash-reporter','--disable-background-networking','--no-first-run','--user-data-dir='+join(job,'profile'),'about:blank'];
const props={episodeKey:'EP003',shotKey:'SHOT01',durationInFrames:150,narrationRevision:1,voiceTakeId:'',verifiedCues:[]};
try{
 await withOfflineBundle({command:'/bin/setpriv',args:chromiumArgs,env,job,root:resolve(bundle)},async call=>{
   const evaluate=async(expression)=>{const r=await call('Runtime.evaluate',{expression,returnByValue:true,awaitPromise:true});if(r.exceptionDetails)throw new Error('Remotion evaluation failed');return r.result.value;};
   const wait=async(expression,stage)=>{for(let i=0;i<100;i++){if(await evaluate(expression))return;await sleep(100);}throw new Error('Remotion readiness timeout: '+stage+' state='+JSON.stringify(await evaluate('({ready:document.readyState,bundle:typeof window.remotion_setBundleMode,render:window.remotion_renderReady,scripts:[...document.scripts].map(s=>s.getAttribute("src")).filter(Boolean).slice(0,4)})')));};
   await call('Emulation.setDeviceMetricsOverride',{width:480,height:270,deviceScaleFactor:1,mobile:false});
   await call('Page.addScriptToEvaluateOnNewDocument',{source:'Object.assign(window,'+JSON.stringify({remotion_inputProps:JSON.stringify(props),remotion_initialFrame:0,remotion_attempt:1,remotion_envVariables:'{}',remotion_audioEnabled:false,remotion_videoEnabled:true,remotion_logLevel:'warn',remotion_puppeteerTimeout:10000,remotion_isMainTab:true,remotion_mediaCacheSizeInBytes:33554432,remotion_initialMemoryAvailable:536870912,remotion_sampleRate:48000,remotion_proxyPort:0})+');window.process={env:{NODE_ENV:"production"}};window.remotion_broadcastChannel=new BroadcastChannel("remotion-video-frame-extraction");'});
   const nav=await call('Page.navigate',{url:OFFLINE_ORIGIN+'/'});console.log('NAVIGATION '+(nav.errorText??'OK'));
   await wait('typeof window.remotion_setBundleMode==="function"','bundle');
   await evaluate('window.remotion_setBundleMode('+JSON.stringify({type:'composition',compositionName:'AT-FACTORY-SHOT',serializedResolvedPropsWithSchema:JSON.stringify(props),compositionDurationInFrames:150,compositionFps:30,compositionHeight:1080,compositionWidth:1920,compositionDefaultCodec:null,compositionDefaultOutName:null,compositionDefaultVideoImageFormat:null,compositionDefaultPixelFormat:null,compositionDefaultProResProfile:null,compositionDefaultSampleRate:null})+');true');
   await wait('window.remotion_renderReady===true','render');
   for(let frame=0;frame<3;frame++){
     await evaluate('window.remotion_setFrame('+frame+',"AT-FACTORY-SHOT",1);true');
     await wait('window.remotion_renderReady===true','render');
     const {data}=await call('Page.captureScreenshot',{format:'png',clip:{x:0,y:0,width:480,height:270,scale:1}});
     const png=Buffer.from(data,'base64');if(png.readUInt32BE(16)!==480||png.readUInt32BE(20)!==270)throw new Error('Unexpected image dimensions');
     const file=join(job,'frame-'+frame+'.png');writeFileSync(file,png,{mode:0o644});
   }
 });
 const run=(cmd,argv)=>spawnSync('/bin/setpriv',[...args,'--',cmd,...argv],{cwd:job,env,encoding:'utf8',timeout:15000,maxBuffer:16384,stdio:['ignore','pipe','pipe']});
 const output=join(job,'synthetic.mp4');
 const result=run('/usr/bin/ffmpeg',['-hide_banner','-loglevel','error','-nostdin','-framerate','30','-i',join(job,'frame-%d.png'),'-c:v','libx264','-pix_fmt','yuv420p','-threads','1',output]);
 if(result.error||result.status!==0)throw new Error('Isolated FFmpeg failed');
 const probe=run('/usr/bin/ffprobe',['-v','error','-select_streams','v:0','-show_entries','stream=codec_name,width,height,nb_frames','-of','json',output]);
 const stream=JSON.parse(probe.stdout).streams[0];
 if(probe.status!==0||stream.codec_name!=='h264'||stream.width!==480||stream.height!==270||Number(stream.nb_frames)!==3)throw new Error('Synthetic MP4 validation failed');
 console.log(JSON.stringify({syntheticRemotionMp4:true,authorizedForGeneratedCode:false,frames:3,width:480,height:270,codec:'h264'}));
}catch(e){console.error('OFFLINE_REMOTION_SMOKE_FAILED '+e.message);process.exitCode=1;}
finally{rmSync(root,{recursive:true,force:true});}
