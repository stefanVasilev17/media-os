import {spawnSync} from 'node:child_process';
import {randomUUID} from 'node:crypto';
import {chmodSync,chownSync,existsSync,mkdtempSync,mkdirSync,readFileSync,rmSync,writeFileSync} from 'node:fs';
import {tmpdir} from 'node:os';
import {join} from 'node:path';
import {fileURLToPath} from 'node:url';

// Trusted synthetic diagnostic only. This is NOT a candidate execution sandbox,
// an admission attestation, a permission to execute model code or a render gate.
export function unixOnlyDiagnosticFilter() {
  const LOAD=0x20, EQ=0x15, SET=0x45, RET=6;
  const KILL=0x80000000, ALLOW=0x7fff0000, EPERM=0x50001;
  const a=[[LOAD,0,0,4],[EQ,1,0,0xc000003e],[RET,0,0,KILL],
    [LOAD,0,0,0],[SET,0,1,0x40000000],[RET,0,0,KILL]];
  // Linux x86_64: connect, io_uring_{setup,enter,register}, ptrace,
  // process_vm_{readv,writev}, pidfd_getfd; never open outbound Unix sockets.
  for(const n of [42,425,426,427,101,310,311,438])
    a.push([EQ,0,1,n],[RET,0,0,EPERM]);
  // socket and socketpair: permit AF_UNIX only so Chromium IPC can start.
  for(const n of [41,53])
    a.push([EQ,0,4,n],[LOAD,0,0,16],[EQ,0,1,1],[RET,0,0,ALLOW],[RET,0,0,EPERM]);
  a.push([RET,0,0,ALLOW]);
  const b=Buffer.alloc(a.length*8);
  a.forEach(([c,jt,jf,k],i)=>{b.writeUInt16LE(c,i*8);b[i*8+2]=jt;b[i*8+3]=jf;b.writeUInt32LE(k,i*8+4);});
  return b;
}

export function probeKernelDiagnostics() {
  const fail=(reason)=>({diagnosticPassed:false,authorizedForGeneratedCode:false,reason});
  if(process.platform!=='linux'||process.arch!=='x64'||process.getuid?.()!==0)
    return fail('REQUIRES_LINUX_X64_ROOT_DIAGNOSTIC');
  let root;
  try {
    root=mkdtempSync(join(tmpdir(),'mediaos-kernel-diagnostic-'));
    chmodSync(root,0o755);
    const job=join(root,'job'), sentinel=join(root,'host-sentinel'), filter=join(root,'filter.bpf');
    mkdirSync(job,{mode:0o700});chownSync(job,65534,65534);
    const nonce=randomUUID();
    writeFileSync(sentinel,nonce,{mode:0o666});chmodSync(sentinel,0o666);
    writeFileSync(filter,unixOnlyDiagnosticFilter(),{mode:0o644});
    const env={PATH:'/usr/local/bin:/usr/bin:/bin',HOME:job,TMPDIR:job,XDG_RUNTIME_DIR:job,OPENSSL_CONF:'/dev/null'};
    const read='read-file,read-dir,execute';
    const write='read-file,read-dir,write-file,truncate,make-reg,make-dir,remove-file,remove-dir,refer,make-sock,make-sym';
    const args=['--reuid=65534','--regid=65534','--clear-groups','--no-new-privs',
      '--seccomp-filter',filter,'--landlock-access','fs:'+read+',write-file,truncate,make-reg,make-dir,remove-file,remove-dir,refer,make-sock,make-sym'];
    for(const dir of ['/usr','/bin','/lib','/lib64'])if(existsSync(dir))args.push('--landlock-rule','path-beneath:'+read+':'+dir);
    for(const [path,rights] of [
      ['/etc/chromium/chromium.conf','read-file'],['/etc/fonts','read-file,read-dir'],
      ['/etc/passwd','read-file'],['/dev/null','read-file,write-file'],
      ['/dev/urandom','read-file'],['/proc','read-dir'],
      ['/proc/sys/fs/inotify/max_user_watches','read-file'],[job,write]
    ])if(existsSync(path))args.push('--landlock-rule','path-beneath:'+rights+':'+path);
    const run=(cmd,argv,extraEnv={})=>spawnSync('/usr/bin/setpriv',[...args,'--',cmd,...argv],
      {cwd:job,env:{...env,...extraEnv},encoding:'utf8',timeout:20000,maxBuffer:65536,stdio:['ignore','pipe','pipe']});
    const node=run(process.execPath,['--input-type=module','-e',`
      import fs from 'node:fs'; import net from 'node:net'; import dgram from 'node:dgram';
      import {fork} from 'node:child_process';
      const [sentinel,job]=process.argv.slice(1);
      const denied=fn=>{try{fn();return false;}catch(e){return ['EACCES','EPERM'].includes(e.code);}};
      if(!denied(()=>fs.readFileSync(sentinel))||!denied(()=>fs.writeFileSync(sentinel,'changed')))process.exit(41);
      fs.writeFileSync(job+'/local','ok');
      const tcp=await new Promise(r=>{const s=net.connect(9,'127.0.0.1');s.once('error',e=>r(e.code==='EPERM'));s.once('connect',()=>{s.destroy();r(false);});});
      const unix=await new Promise(r=>{const s=net.connect(job+'/missing.sock');s.once('error',e=>r(e.code==='EPERM'));s.once('connect',()=>{s.destroy();r(false);});});
      const udp=await new Promise(r=>{const s=dgram.createSocket('udp4');s.once('error',e=>{s.close();r(e.code==='EPERM');});s.bind(0,()=>{s.close();r(false);});});
      if(!tcp||!unix||!udp)process.exit(42);
      fs.writeFileSync(job+'/child.cjs','process.send(123);process.disconnect()');
      const ipc=await new Promise(r=>{const child=fork(job+'/child.cjs',[],{stdio:['ignore','ignore','ignore','ipc']});child.once('message',m=>r(m===123));child.once('error',()=>r(false));child.once('exit',()=>r(false));});
      if(!ipc)process.exit(43);
      console.log('SYNTHETIC_NODE_PASS');
    `,sentinel,job]);
    if(node.error||node.status!==0||node.stdout.trim()!=='SYNTHETIC_NODE_PASS'||readFileSync(sentinel,'utf8')!==nonce)
      return fail('NODE_FILESYSTEM_NETWORK_IPC_DIAGNOSTIC_FAILED');
    const chromium=run('/usr/bin/chromium',['--headless','--no-sandbox','--disable-gpu','--disable-dev-shm-usage',
      '--disable-breakpad','--disable-crash-reporter','--disable-background-networking','--no-first-run',
      '--user-data-dir='+join(job,'profile'),'--dump-dom','data:text/html,<h1>MEDIAOS_PRIVATE_TMP</h1>']);
    if(chromium.error||chromium.status!==0||!chromium.stdout.includes('<h1>MEDIAOS_PRIVATE_TMP</h1>'))
      return fail('CHROMIUM_PRIVATE_TMP_DIAGNOSTIC_FAILED');
    // Keep WebGL a separate positive check; HTML success is not a Three.js rendering pass.
    const webgl=run('/usr/bin/chromium',['--headless','--no-sandbox','--use-gl=angle','--use-angle=gl',
      '--ozone-platform=headless','--ignore-gpu-blocklist','--disable-gpu-compositing','--disable-dev-shm-usage',
      '--disable-breakpad','--disable-crash-reporter','--disable-background-networking','--no-first-run',
      '--user-data-dir='+join(job,'webgl-profile'),'--dump-dom',
      'data:text/html,<canvas id=c width=4 height=4></canvas><p id=r></p><script>let g=c.getContext("webgl2");if(g){g.clearColor(1,0,0,1);g.clear(g.COLOR_BUFFER_BIT);let b=new Uint8Array(4);g.readPixels(0,0,1,1,g.RGBA,g.UNSIGNED_BYTE,b);r.textContent=b.join(",")}else r.textContent="NO_WEBGL"</script>'],
      {LIBGL_ALWAYS_SOFTWARE:'1',GALLIUM_DRIVER:'llvmpipe',MESA_LOADER_DRIVER_OVERRIDE:'llvmpipe',EGL_PLATFORM:'surfaceless'});
    const graphicsDiagnosticPassed=!webgl.error&&webgl.status===0&&webgl.stdout.includes('<p id="r">255,0,0,255</p>');
    return {diagnosticPassed:true,graphicsDiagnosticPassed,authorizedForGeneratedCode:false,
      reason:graphicsDiagnosticPassed?'TRUSTED_SYNTHETIC_DIAGNOSTICS_PASSED':'WEBGL_DIAGNOSTIC_FAILED'};
  } catch {return fail('KERNEL_DIAGNOSTIC_UNAVAILABLE');}
  finally {if(root)rmSync(root,{recursive:true,force:true});}
}

if(process.argv[1]&&fileURLToPath(import.meta.url)===process.argv[1]){
  const result=probeKernelDiagnostics();
  console.log(JSON.stringify(result));
  if(!result.diagnosticPassed||!result.graphicsDiagnosticPassed)process.exitCode=1;
}
