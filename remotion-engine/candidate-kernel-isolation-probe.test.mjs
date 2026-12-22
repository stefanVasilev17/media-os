import {test} from 'node:test';
import assert from 'node:assert/strict';
import {unixOnlyDiagnosticFilter,probeKernelDiagnostics} from './candidate-kernel-isolation-probe.mjs';

function runFilter(n,arg=0,arch=0xc000003e,type=1) {
  const b=unixOnlyDiagnosticFilter();let a=0;
  for(let i=0;i<b.length/8;i++){
    const o=i*8,c=b.readUInt16LE(o),k=b.readUInt32LE(o+4);
    if(c===0x20)a=({0:n,4:arch,16:arg,24:type})[k];
    else if(c===0x54)a&=k;
    else if(c===0x15||c===0x45)i+=b[o+((c===0x15?a===k:(a&k)!==0)?2:3)];
    else if(c===6)return k;
    else throw new Error('Unsupported BPF');
  }
  throw new Error('No return');
}
test('rejects alternate architecture and x32 ABI',()=>{
  assert.equal(runFilter(41,1,0x40000003),0x80000000);
  assert.equal(runFilter(0x40000029,1),0x80000000);
});
test('rejects external network sockets and all connect calls',()=>{
  for(const syscall of [41,53])for(const family of [2,10,16,17,40])assert.equal(runFilter(syscall,family),0x50001);
  assert.equal(runFilter(42,1),0x50001);
});
test('permits Unix socket and socketpair but rejects selected bypass syscalls',()=>{
  assert.equal(runFilter(41,1),0x7fff0000);
  assert.equal(runFilter(53,1),0x7fff0000);
  for(const syscall of [425,426,427,101,310,311,438])assert.equal(runFilter(syscall),0x50001);
});
test('blocks outbound Unix datagrams, named listeners and cross-process IPC',()=>{
  assert.equal(runFilter(41,1,0xc000003e,2),0x50001);
  assert.equal(runFilter(41,1,0xc000003e,1|0x80000),0x7fff0000);
  assert.equal(runFilter(41,1,0xc000003e,5),0x7fff0000);
  assert.equal(runFilter(53,1,0xc000003e,2),0x7fff0000);
  for(const syscall of [49,50,29,30,31,64,65,66,67,68,69,70,71,248,249,250,298,303,304,312,321,323,434,440,448])assert.equal(runFilter(syscall),0x50001);
  assert.equal(runFilter(1),0x7fff0000);
});
test('diagnostic cannot authorize generated code',()=>{
  if(process.getuid?.()!==0)assert.deepEqual(probeKernelDiagnostics(),{
    diagnosticPassed:false,authorizedForGeneratedCode:false,reason:'REQUIRES_LINUX_X64_ROOT_DIAGNOSTIC'});
});
