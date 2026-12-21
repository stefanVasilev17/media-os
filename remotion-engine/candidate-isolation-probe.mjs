import {spawnSync} from 'node:child_process';
import {randomUUID} from 'node:crypto';
import {mkdtempSync,writeFileSync,rmSync,readlinkSync,existsSync} from 'node:fs';
import {tmpdir} from 'node:os';
import {join} from 'node:path';
import {fileURLToPath} from 'node:url';

// A trusted capability probe, not an attestation of arbitrary candidate execution.
// Never run model source in this process or use the result as render authorization.
export function probeIsolation({binary='/usr/bin/bwrap'}={}) {
  const work=mkdtempSync(join(tmpdir(),'mediaos-isolation-probe-'));
  try {
    const sentinel=join(work,'host-only');
    writeFileSync(sentinel,randomUUID(),{mode:0o600});
    const nonce=randomUUID();
    const network=readlinkSync('/proc/self/ns/net');
    const pid=readlinkSync('/proc/self/ns/pid');
    const mount=readlinkSync('/proc/self/ns/mnt');
    const args=['--unshare-all','--disable-userns','--die-with-parent','--new-session',
      '--clearenv','--cap-drop','ALL','--proc','/proc','--dev','/dev','--tmpfs','/tmp'];
    for(const dir of ['/usr','/bin','/lib','/lib64'])if(existsSync(dir))args.push('--ro-bind',dir,dir);
    args.push('--chdir','/tmp','--setenv','PATH','/usr/local/bin:/usr/bin:/bin',
      '--setenv','HOME','/tmp','--',process.execPath,'--input-type=module','-e',`
      import {existsSync,readlinkSync,readFileSync} from 'node:fs';
      import {networkInterfaces} from 'node:os';
      const [sentinel,network,pid,mount,nonce]=process.argv.slice(1);
      if(existsSync(sentinel)||process.env.MEDIAOS_SYNTHETIC_PROBE_SECRET!==undefined)process.exit(41);
      if(readlinkSync('/proc/self/ns/net')===network||readlinkSync('/proc/self/ns/pid')===pid||readlinkSync('/proc/self/ns/mnt')===mount)process.exit(42);
      if(Object.values(networkInterfaces()).flat().some(n=>!n.internal))process.exit(43);
      const caps=readFileSync('/proc/self/status','utf8').match(/^CapEff:\\s*([0-9a-f]+)$/m);
      if(!caps||BigInt('0x'+caps[1])!==0n)process.exit(44);
      console.log(nonce);
      `,sentinel,network,pid,mount,nonce);
    // Even the trusted bwrap process receives only a synthetic secret and PATH, never production env.
    const result=spawnSync(binary,args,{encoding:'utf8',timeout:15000,maxBuffer:16384,
      env:{PATH:'/usr/local/bin:/usr/bin:/bin',MEDIAOS_SYNTHETIC_PROBE_SECRET:nonce},stdio:['ignore','pipe','pipe']});
    if(result.error||result.status!==0||result.stdout.trim()!==nonce)return {supported:false,reason:'ISOLATION_PROBE_FAILED'};
    if(!existsSync(sentinel))return {supported:false,reason:'HOST_SENTINEL_CHANGED'};
    return {supported:true,reason:'SYNTHETIC_NAMESPACE_PROBE_PASSED'};
  } catch {return {supported:false,reason:'ISOLATION_PROBE_UNAVAILABLE'};}
  finally {rmSync(work,{force:true,recursive:true});}
}
if(process.argv[1]&&fileURLToPath(import.meta.url)===process.argv[1]){
  const result=probeIsolation();
  console.log(JSON.stringify(result));
  if(!result.supported)process.exitCode=1;
}
