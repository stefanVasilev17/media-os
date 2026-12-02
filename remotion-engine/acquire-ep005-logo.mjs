import fs from 'node:fs/promises';
import {createHash} from 'node:crypto';
import path from 'node:path';
const url='https://www.rockstargames.com/VI/_next/static/media/vi.0hxa9~pf214xe.png?akim=1&imdensity=1&imwidth=3840';
const target='public/ep005/gta-vi-logo.png';
const required=[
 ['src/components/architectural-thinking/ATVisualPrimitives.tsx','f815c849d1b77c7cbe609f74a15b8104e88a2ffe'],
 ['src/components/architectural-thinking/ATReadableTermCardPolicy.mjs','e2b6309380261a7fa031ecc9d1fe1800da87afe9']
];
for(const [file,expected] of required){const b=await fs.readFile(file);const observed=createHash('sha1').update('blob '+b.length+'\0').update(b).digest('hex');if(observed!==expected)throw Error('EP005_REUSED_SOURCE_DRIFT '+file);console.log('EP005_REUSED_SOURCE_PIN_PASS '+file+' '+observed);}
const res=await fetch(url,{redirect:'error',signal:AbortSignal.timeout(45000),headers:{'Accept':'image/png','User-Agent':'ArchitecturalThinking-PrivateReview/1.0'}});
if(!res.ok||!res.headers.get('content-type')?.toLowerCase().includes('image/png'))throw Error('EP005_OFFICIAL_LOGO_UNAVAILABLE '+res.status);
const reader=res.body.getReader(),chunks=[];let total=0;
while(true){const {done,value}=await reader.read();if(done)break;total+=value.length;if(total>12000000){await reader.cancel();throw Error('EP005_LOGO_TOO_LARGE');}chunks.push(value);}
const data=Buffer.concat(chunks);
if(data.length<10000||!data.subarray(0,8).equals(Buffer.from([137,80,78,71,13,10,26,10])))throw Error('EP005_OFFICIAL_LOGO_INVALID_PNG');
const width=data.readUInt32BE(16),height=data.readUInt32BE(20);
if(width<300||height<200||width>8000||height>8000||width/height<1.1||width/height>2.2)throw Error('EP005_LOGO_INVALID_DIMENSIONS');
const sha256=createHash('sha256').update(data).digest('hex');
await fs.mkdir(path.dirname(target),{recursive:true});await fs.writeFile(target,data);
await fs.writeFile('ep005-logo-build-receipt.json',JSON.stringify({url,sha256,width,height,bytes:data.length,usage:'PRIVATE_DIRECTOR_REVIEW_ONLY; PUBLICATION_RIGHTS_REVIEW_PENDING'}));
console.log('EP005_OFFICIAL_LOGO_ACQUIRED sha256='+sha256+' width='+width+' height='+height+' bytes='+data.length);
