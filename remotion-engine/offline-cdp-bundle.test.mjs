import {test} from 'node:test';
import assert from 'node:assert/strict';
import {mkdtemp,writeFile,symlink,rm} from 'node:fs/promises';
import {tmpdir} from 'node:os';
import {join} from 'node:path';
import {bundleRequestPath,readBundleAsset} from './offline-cdp-bundle.mjs';
test('only explicit offline origin and GET are accepted',()=>{
  assert.equal(bundleRequestPath('https://mediaos.invalid/','GET'),'index.html');
  assert.equal(bundleRequestPath('https://mediaos.invalid/public/model.glb','GET'),'public/model.glb');
  for(const u of ['http://mediaos.invalid/','https://mediaos.invalid.evil/','https://other.invalid/','file:///etc/passwd','https://mediaos.invalid/a%2f..%2fsecret','https://mediaos.invalid/a%00.js','https://mediaos.invalid/a.js?x=1','https://mediaos.invalid/a%5cb.js'])assert.equal(bundleRequestPath(u,'GET'),null,u);
  assert.equal(bundleRequestPath('https://mediaos.invalid/a.js','POST'),null);
});
test('serves only known bounded regular bundle files, not symlinks',async()=>{
  const root=await mkdtemp(join(tmpdir(),'cdp-bundle-test-'));
  try{
    await writeFile(join(root,'index.html'),'fixture');
    await writeFile(join(root,'secret.txt'),'never');
    await symlink('/etc/passwd',join(root,'link.js'));
    assert.equal((await readBundleAsset(root,'https://mediaos.invalid/','GET')).bytes.toString(),'fixture');
    assert.equal(await readBundleAsset(root,'https://mediaos.invalid/link.js','GET'),null);
    assert.equal(await readBundleAsset(root,'https://mediaos.invalid/secret.txt','GET'),null);
    assert.equal(await readBundleAsset(root,'https://mediaos.invalid/missing.js','GET'),null);
  }finally{await rm(root,{recursive:true,force:true});}
});
