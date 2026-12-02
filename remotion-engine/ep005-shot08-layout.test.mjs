import test from 'node:test';
import assert from 'node:assert/strict';
import {PREVIEW,shot08State,REGION_A,REGION_B,REGION_C,ENDPOINT,REGION_LABEL_OFFSETS,REGION_LABEL_WIDTH,REGION_LABEL_PATCH_MAX_HEIGHT,REGION_LABEL_BASE_MAX_HEIGHT,REQUEST_ROUTES,REPLICATION_ROUTES} from './src/episodes/ep005/Shot08State.ts';
const regions=[REGION_A,REGION_B,REGION_C];
const sub=(a,b)=>a.map((v,i)=>v-b[i]);
const dot=(a,b)=>a.reduce((n,v,i)=>n+v*b[i],0);
const cross=(a,b)=>[a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]];
const norm=v=>v.map(n=>n/Math.hypot(...v));
function projector(p){const h=p.wide*(1-p.handoff),x=p.lookX,off=p.offsetY;
 const target=[x,1.65+off,0],eye=[x+4.9+(1.8-4.9)*h,5.1+(28-5.1)*h+off,22-2*h];
 const z=norm(sub(eye,target)),r=norm(cross([0,1,0],z)),u=cross(z,r);
 return v=>{const d=sub(v,target);return [960+p.zoom*dot(d,r),540-p.zoom*dot(d,u)];};
}
function bounds(project,at,half,scale=1){const points=[];for(const x of [-1,1])for(const y of [-1,1])for(const z of [-1,1])points.push(project(at.map((v,i)=>v+[x,y,z][i]*half[i]*scale)));return [Math.min(...points.map(p=>p[0])),Math.min(...points.map(p=>p[1])),Math.max(...points.map(p=>p[0])),Math.max(...points.map(p=>p[1]))];}
function centered(project,at,dx,dy,w,h){const [x,y]=project(at);return [x+dx-w/2,y+dy-h/2,x+dx+w/2,y+dy+h/2];}
const overlap=(a,b,pad=0)=>a[0]-pad<b[2]&&a[2]+pad>b[0]&&a[1]-pad<b[3]&&a[3]+pad>b[1];
function routeSamples(project,paths){const out=[];for(const route of paths)for(let i=1;i<route.length;i++)for(let n=0;n<=40;n++){const a=route[i-1],b=route[i],t=n/40;out.push(project([a[0]+(b[0]-a[0])*t,.48,a[2]+(b[2]-a[2])*t]));}return out;}
test('all visible region status cards reserve separate screen lanes from bodies and moving packets',()=>{
 const p=PREVIEW;let sampled=0;for(let f=0;f<p.durationInFrames;f+=2){const s=shot08State(f,p);if(s.overview<=.005)continue;sampled++;const project=projector(s.pose);
 const bodies=regions.map((at,i)=>bounds(project,at,[1.4,1.45,1.18],i===0?1:s.reveal));
 bodies.push(bounds(project,ENDPOINT,[1.14,.51,.81],s.reveal),bounds(project,[6.5,1.06,0],[1.35,1.06,1.36]),bounds(project,[-.8,1.4,-7.2],[1.9,.9,.98]),bounds(project,[2.6,.81,-3.15],[1.03,.578,.69]),bounds(project,[2.6,.81,3.15],[1.03,.578,.69]));
 const endpoint=centered(project,[ENDPOINT[0],1.45,ENDPOINT[2]],0,-61,360,52);
 const protectedRects=[...bodies,endpoint,[112,45,830,100],[1550,36,1840,100],[112,122,532,280],[112,800,652,968]];
 const labels=regions.map((at,i)=>centered(project,at,...REGION_LABEL_OFFSETS[i],REGION_LABEL_WIDTH,s.patch>.005?REGION_LABEL_PATCH_MAX_HEIGHT:REGION_LABEL_BASE_MAX_HEIGHT));
 const packets=routeSamples(project,s.replication>.005?[...REQUEST_ROUTES,...REPLICATION_ROUTES]:REQUEST_ROUTES);
 for(let i=0;i<labels.length;i++){const l=labels[i];assert.ok(l[0]>=24&&l[1]>=24&&l[2]<=1896&&l[3]<=930,'safe frame '+f+' region '+i+' '+l);for(const b of protectedRects)assert.ok(!overlap(l,b,6),'label/body '+f+' region '+i+' '+l+' '+b);for(let j=i+1;j<labels.length;j++)assert.ok(!overlap(l,labels[j],6),'label collision '+f);for(const [x,y] of packets)assert.ok(!(x>l[0]-15&&x<l[2]+15&&y>l[1]-15&&y<l[3]+15),'packet/label '+f+' region '+i+' '+[x,y]+' '+l);}
 }assert.ok(sampled>500);
});
