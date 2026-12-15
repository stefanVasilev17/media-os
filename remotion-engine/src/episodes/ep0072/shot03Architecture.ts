import {IDS,LEAD,ease,shot03State,type Timeline} from './shot03Timing.ts';

// V2: a quiet, persistent architecture. One teaching idea at a time.
// The card and terminal never move after the inherited camera transition.
// All copy is fixed audience-facing English. No external markup is interpolated.
export const BOXES={
 card:{x:100,y:260,w:560,h:360},
 terminal:{x:980,y:260,w:840,h:360},
 ca:{x:100,y:780,w:460,h:124},
 issuer:{x:730,y:780,w:460,h:124},
 chip:{x:1360,y:780,w:460,h:124}
} as const;
export const ROUTES={
 cardRead:[[660,440],[980,440]],
 caIssuer:[[560,842],[730,842]],
 issuerChip:[[1190,842],[1360,842]]
} as const;
const CY='#68E5FF', MINT='#73FFD0', AMBER='#F8BB75', WHITE='#F5FCFF', MUTED='#A9C6DA';
const clamp=(v:number)=>Math.max(0,Math.min(1,v));
export function routePoint(route:readonly (readonly [number,number])[],progress:number){
 const lengths=route.slice(1).map((p,i)=>Math.hypot(p[0]-route[i][0],p[1]-route[i][1]));
 const total=lengths.reduce((a,b)=>a+b,0);let remaining=clamp(progress)*total;
 for(let i=0;i<lengths.length;i++){if(remaining<=lengths[i]||i===lengths.length-1){const f=lengths[i]?remaining/lengths[i]:0;return [route[i][0]+(route[i+1][0]-route[i][0])*f,route[i][1]+(route[i+1][1]-route[i][1])*f] as const;}remaining-=lengths[i];}
 throw Error('EMPTY_ROUTE');
}
const text=(x:number,y:number,value:string,size=36,color=WHITE,weight=650,anchor='start')=>`<text x="${x}" y="${y}" fill="${color}" font-size="${size}" font-weight="${weight}" text-anchor="${anchor}">${value}</text>`;
const rect=(x:number,y:number,w:number,h:number,border:string,fill='url(#node)',radius=22)=>`<rect x="${x}" y="${y}" width="${w}" height="${h}" rx="${radius}" fill="${fill}" stroke="${border}" stroke-width="2.6"/>`;
const group=(alpha:number,markup:string)=>alpha<=0?'':`<g opacity="${alpha}">${markup}</g>`;
const node=(box:{x:number;y:number;w:number;h:number},label:string,color:string)=>rect(box.x,box.y,box.w,box.h,color)+text(box.x+box.w/2,box.y+77,label,37,WHITE,750,'middle');
function rail(route:readonly (readonly [number,number])[],color:string,alpha:number,clock:number){
 const d=route.map((p,i)=>(i?'L':'M')+p[0]+' '+p[1]).join(' '),end=route[route.length-1];
 let result=`<path d="${d}" fill="none" stroke="${color}" stroke-width="5.4" opacity=".22"/><path d="${d}" fill="none" stroke="${color}" stroke-width="2.6"/><path d="M${end[0]-15} ${end[1]-8}L${end[0]-2} ${end[1]}L${end[0]-15} ${end[1]+8}" fill="none" stroke="${color}" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round"/>`;
 // One finite packet, never decorative repeating traffic.
 if(clock>0&&clock<1){const [x,y]=routePoint(route,clock);result+=`<circle cx="${x}" cy="${y}" r="8" fill="${color}" opacity=".17"/><circle cx="${x}" cy="${y}" r="4.5" fill="${color}"/>`;}
 return group(alpha,result);
}
export function architectureMarkup(frame:number,t:Timeline){
 const s=shot03State(frame,t),c=t.cueFrames;
 const opening=frame<LEAD?0:ease((frame-LEAD+1)/14);
 const first=c[IDS[0]],second=c[IDS[1]],third=c[IDS[2]],fourth=c[IDS[3]];
 const chainSpan=Math.max(1,fourth-third);
 const step=Math.min(18,Math.max(1,Math.floor(chainSpan/4)));
 const reveal=(start:number)=>frame<start?0:ease((frame-start+1)/Math.max(1,Math.min(12,step)));
 const cardFlow=(frame-first)/42,caFlow=(frame-third-step)/32,issuerFlow=(frame-third-2*step)/32;
 const local=group(s.chip,
   text(1400,432,'Local chip check',52,MINT,800,'middle')+
   text(1400,497,'No bank call for this check',34,MUTED,600,'middle')+
   rail(ROUTES.cardRead,CY,1,cardFlow)+text(820,403,'Read chip',31,CY,700,'middle'));
 // Persistent top architecture: card, terminal, one straight technical rail.
 const content=group(opening,
   text(960,129,'How the terminal trusts a chip',68,WHITE,850,'middle')+
   `<path d="M700 161H1220" stroke="${CY}" stroke-width="2.6" opacity=".65"/>`+
   text(380,665,'EMV card',42,WHITE,750,'middle')+
   rect(980,260,840,360,CY)+text(1400,333,'Payment terminal',48,WHITE,800,'middle')+
   `<path d="M1040 366H1760" stroke="#30495e" stroke-width="1.5"/>`+
   local+
   group(s.distinction,text(1400,574,'Payment approval is separate',33,AMBER,700,'middle')));
 // The boundary lesson is replaced by the trust chain, not stacked beneath it.
 const boundary=frame>=second&&frame<third?group(s.distinction,
   text(960,856,'Authentic chip ≠ approved payment',55,WHITE,800,'middle')):'';
 const chain=frame>=third?group(s.chain,
   text(960,735,'A chain of signed certificates',44,WHITE,750,'middle')+
   node(BOXES.ca,'CA public key',CY)+
   group(reveal(third+step),node(BOXES.issuer,'Issuer certificate',CY)+rail(ROUTES.caIssuer,CY,1,caFlow))+
   group(reveal(third+2*step),node(BOXES.chip,'Chip certificate',CY)+rail(ROUTES.issuerChip,CY,1,issuerFlow))):'';
 const rsa=group(s.rsa,text(960,1000,'RSA can verify certificate signatures',39,AMBER,750,'middle'));
 return `<svg xmlns="http://www.w3.org/2000/svg" width="1920" height="1080" viewBox="0 0 1920 1080" font-family="Inter,Arial,sans-serif"><defs><linearGradient id="node" x2="1" y2="1"><stop stop-color="#0A2139"/><stop offset="1" stop-color="#040D1C"/></linearGradient></defs>${content}${boundary}${chain}${rsa}</svg>`;
}
