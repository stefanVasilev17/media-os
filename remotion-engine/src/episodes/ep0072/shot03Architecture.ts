import {IDS,shot03State,type Timeline} from './shot03Timing.ts';

// Episode-local layout, following EP002/EP003 cyan technical containers and port rails.
// All strings are fixed audience labels. No external markup or data is interpolated.
export const BOXES={card:{x:80,y:220,w:480,h:315},chip:{x:80,y:590,w:480,h:340},terminal:{x:670,y:220,w:500,h:710},authorization:{x:1280,y:220,w:560,h:180},trust:{x:1280,y:430,w:560,h:500}} as const;
export const ROUTES={cardRead:[[560,375],[670,375]],chipBoundary:[[320,535],[320,590]],trustReturn:[[1280,710],[1170,710]]} as const;
const CY='#68E5FF', MINT='#73FFD0', AMBER='#F8BB75', WHITE='#F5FCFF', MUTED='#A9C6DA', VIOLET='#9184FF';
const clamp=(v:number)=>Math.max(0,Math.min(1,v));
export function routePoint(route:readonly (readonly [number,number])[],progress:number){
 const lengths=route.slice(1).map((p,i)=>Math.hypot(p[0]-route[i][0],p[1]-route[i][1]));
 const total=lengths.reduce((a,b)=>a+b,0);let remaining=clamp(progress)*total;
 for(let i=0;i<lengths.length;i++){if(remaining<=lengths[i]||i===lengths.length-1){const f=lengths[i]?remaining/lengths[i]:0;return [route[i][0]+(route[i+1][0]-route[i][0])*f,route[i][1]+(route[i+1][1]-route[i][1])*f] as const;}remaining-=lengths[i];}
 throw Error('EMPTY_ROUTE');
}
const text=(x:number,y:number,value:string,size=29,color=WHITE,weight=700,anchor='start')=>`<text x="${x}" y="${y}" fill="${color}" font-size="${size}" font-weight="${weight}" text-anchor="${anchor}">${value}</text>`;
const rect=(x:number,y:number,w:number,h:number,border:string,fill='url(#node)',radius=18)=>`<rect x="${x}" y="${y}" width="${w}" height="${h}" rx="${radius}" fill="${fill}" stroke="${border}" stroke-width="2.5"/>`;
const group=(alpha:number,markup:string)=>alpha<=0?'':`<g opacity="${alpha}">${markup}</g>`;
const row=(x:number,y:number,w:number,label:string,detail:string,color:string)=>rect(x,y,w,65,color,'#091D30',12)+text(x+18,y+28,label,25,WHITE,750)+text(x+18,y+51,detail,21,color,650);
function rail(route:readonly (readonly [number,number])[],color:string,alpha:number,clock:number){
 const path=route.map((p,i)=>(i?'L':'M')+p[0]+' '+p[1]).join(' ');
 let result=`<path d="${path}" fill="none" stroke="${color}" stroke-width="5.4" opacity=".20"/><path d="${path}" fill="none" stroke="${color}" stroke-width="2.6"/>`;
 for(let i=0;i<3;i++){const t=clock-i*.16;if(t<=0||t>=1)continue;const [x,y]=routePoint(route,t);result+=`<circle cx="${x}" cy="${y}" r="5" fill="${color}" opacity="${Math.min(1,t*10,(1-t)*10)}"/>`;}
 return group(alpha,result);
}
export function architectureMarkup(frame:number,t:Timeline){
 const s=shot03State(frame,t),c=t.cueFrames;
 const clock=(i:number)=>Math.max(0,(frame-c[IDS[i]])/55);
 const content=group(s.chip,
  text(88,110,'Local chip authentication',60,WHITE,850)+`<path d="M88 137H630" stroke="${CY}" stroke-width="2" opacity=".75"/>`+
  rect(80,220,480,315,CY,'none')+text(100,253,'EMV card',25,CY,750)+
  rect(80,590,480,340,VIOLET)+text(320,630,'Inside the chip',32,WHITE,800,'middle')+
  row(100,654,440,'Secure processor','Local processing',CY)+row(100,733,440,'Protected private key','Never leaves the chip',AMBER)+row(100,812,440,'Crypto engine','Cryptographic operations',CY)+
  rect(670,220,500,710,CY)+text(700,272,'POS terminal',40,WHITE,840)+text(700,312,'LOCAL AUTHENTICATION',23,MINT,750)+
  row(700,348,440,'Card data','Read from the chip',CY)+
  rect(700,466,440,230,VIOLET,'#091426',14)+text(724,510,'Local verification',34,WHITE,800)+
  text(724,559,'Card authenticity',29,WHITE,690)+text(724,602,'Terminal-side checks',25,MUTED,600)+
  text(700,795,'No issuer call required',30,MINT,760)+text(700,836,'for this local check',26,MUTED,600)+
  rail(ROUTES.cardRead,CY,1,clock(0))+rail(ROUTES.chipBoundary,AMBER,1,clock(0)));
 const boundary=group(s.distinction,rect(1280,220,560,180,AMBER)+text(1310,272,'Separate decisions',35,WHITE,840)+
  row(1310,302,500,'Payment authorization','Not guaranteed by authentication',AMBER));
 const chain=group(s.chain,rect(1280,430,560,500,VIOLET,'#071626',18)+text(1310,473,'Certificate trust chain',32,WHITE,800)+
  row(1310,500,500,'Trusted CA public key','Terminal trust anchor',AMBER)+
  row(1310,607,500,'Issuer certificate','Issuer public key',CY)+
  row(1310,714,500,'Chip certificate','Chip public key',CY)+
  rail([[1560,565],[1560,607]],CY,1,clock(2))+rail([[1560,672],[1560,714]],CY,1,clock(2)-.35)+
  text(1310,844,'Validate signed certificates',25,MINT,700)+rail(ROUTES.trustReturn,CY,1,clock(2)-.7)+text(1125,743,'Trust input',21,CY,650,'end'));
 const rsa=group(s.rsa,rect(700,875,440,38,AMBER,'#261B13',10)+text(920,902,'RSA · possible trust mechanism',22,AMBER,780,'middle'));
 return `<svg xmlns="http://www.w3.org/2000/svg" width="1920" height="1080" viewBox="0 0 1920 1080" font-family="Inter,Arial,sans-serif"><defs><linearGradient id="node" x2="1" y2="1"><stop stop-color="#0A2139"/><stop offset="1" stop-color="#040D1C"/></linearGradient></defs>${content}${boundary}${chain}${rsa}</svg>`;
}
