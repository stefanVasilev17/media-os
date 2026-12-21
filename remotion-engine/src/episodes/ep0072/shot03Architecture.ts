import {IDS,LEAD,ease,shot03State,type Timeline} from './shot03Timing.ts';
import {AT_PREMIUM_PALETTE,AT_PREMIUM_FONT,premiumText as text,premiumIcon} from '../../components/architectural-thinking/ATPremiumGlassV1.ts';

// V5: clean system-design panels and single straight arrows; original cue clock unchanged.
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
const {cyan:CY,mint:MINT,amber:AMBER,white:WHITE,muted:MUTED}=AT_PREMIUM_PALETTE;
const clamp=(v:number)=>Math.max(0,Math.min(1,v));
export function routePoint(route:readonly (readonly [number,number])[],progress:number){
 const lengths=route.slice(1).map((p,i)=>Math.hypot(p[0]-route[i][0],p[1]-route[i][1]));
 const total=lengths.reduce((a,b)=>a+b,0);let remaining=clamp(progress)*total;
 for(let i=0;i<lengths.length;i++){if(remaining<=lengths[i]||i===lengths.length-1){const f=lengths[i]?remaining/lengths[i]:0;return [route[i][0]+(route[i+1][0]-route[i][0])*f,route[i][1]+(route[i+1][1]-route[i][1])*f] as const;}remaining-=lengths[i];}
 throw Error('EMPTY_ROUTE');
}
const group=(alpha:number,markup:string)=>alpha<=0?'':`<g opacity="${alpha}">${markup}</g>`;
// Shot-local flat materials; shared glass primitives and other shots are untouched.
const PANEL='#0C1B26',HEADER='#203747',BORDER='#8296A3',ARROW='#DCE7EE',ICON='#DCE7EE';
const amberNotice=(x:number,y:number,w:number,h:number,r:number)=>`<rect data-material="s03v5-amber-notice" x="${x}" y="${y}" width="${w}" height="${h}" rx="${r}" fill="#292B25" stroke="#A78B54" stroke-width="2"/>`;
const icon=(kind:'key'|'certificate'|'chip',x:number,y:number,size:number)=>premiumIcon(kind,x,y,size).replace('#78EAF0',ICON);
function rail(route:readonly (readonly [number,number])[],color:string,alpha:number,clock:number){
 const [x,y]=route[0],[end,ey]=route[route.length-1];
 const tip=end-5,head=tip-19;
 // One directed relationship, one straight shaft and one simple filled arrowhead.
 let result=`<g data-flow="s03v5-system-arrow"><path d="M${x+5} ${y}H${head}" fill="none" stroke="${ARROW}" stroke-width="4" stroke-linecap="butt"/><path d="M${head} ${ey-11}L${tip} ${ey}L${head} ${ey+11}Z" fill="${ARROW}"/></g>`;
 // A single finite on-shaft highlight, driven by the existing cue clock, not a second route.
 if(clock>0&&clock<1){const [px,py]=routePoint(route,clock),p=Math.max(x+5,Math.min(head,px)),tail=Math.max(x+5,p-38);
  result+=`<path data-flow-packet="s03v5-on-shaft" d="M${tail} ${py}H${p}" fill="none" stroke="${color}" stroke-width="4" stroke-linecap="butt"/>`;
 }
 return group(alpha,result);
}
function terminalChassis(){
 return `<g data-terminal="s03v5-system-panel"><rect x="980" y="260" width="840" height="360" rx="24" fill="${PANEL}"/>
 <path d="M1004 260H1796Q1820 260 1820 284V361H980V284Q980 260 1004 260Z" fill="${HEADER}"/>
 <rect x="980" y="260" width="840" height="360" rx="24" fill="none" stroke="${BORDER}" stroke-width="2.5"/>
 <path d="M981 361H1819" stroke="#536976" stroke-width="1.5"/>
 </g>`+text(1400,333,'Payment terminal',48,WHITE,780,'middle');
}
function terminalLocal(){
 return `<g data-terminal="s03v5-verification-module">
 <rect x="1038" y="389" width="143" height="126" rx="16" fill="#203747"/>
 ${icon('chip',1066,407,88)}
 <rect x="1090" y="431" width="39" height="39" rx="4" fill="#203747"/>
 <path d="M1097 450l9 9 17-19" fill="none" stroke="${ICON}" stroke-width="4.5" stroke-linecap="round" stroke-linejoin="round"/>
 <path d="M1200 390V514" stroke="#607682" stroke-width="1.8"/>
 </g>`+text(1488,440,'Local chip check',52,MINT,800,'middle')+text(1488,497,'No bank call for this check',34,MUTED,600,'middle');
}
function certificate(b:{x:number;y:number;w:number;h:number},label:string,kind:'key'|'certificate'|'chip'){
 return `<g data-material="s03v5-system-node"><rect x="${b.x}" y="${b.y}" width="${b.w}" height="${b.h}" rx="20" fill="${PANEL}" stroke="${BORDER}" stroke-width="2.5"/>
 ${icon(kind,b.x+32,b.y+30,64)}
 <path d="M${b.x+121} ${b.y+29}V${b.y+b.h-29}" stroke="#607682" stroke-width="1.4"/>
 ${text(b.x+143,b.y+76,label,35,WHITE,720)}</g>`;
}
function rsaInsight(){
 return `<g data-insight="s03v5-rsa">${amberNotice(467,949,986,80,18)}</g>`+text(960,1003,'RSA can verify certificate signatures',39,AMBER,750,'middle');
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
   terminalLocal()+
   rail(ROUTES.cardRead,CY,1,cardFlow));
 // Persistent top architecture: original 3D card and clean system panel.
 const content=group(opening,
   text(960,129,'How the terminal trusts a chip',68,WHITE,800,'middle')+
   text(380,665,'EMV card',42,WHITE,750,'middle')+
   terminalChassis()+
   local+
   group(s.chain,amberNotice(1080,531,640,62,18)+text(1400,574,'Payment approval is separate',33,AMBER,740,'middle')));
 // The boundary lesson is replaced by the trust chain, not stacked beneath it.
 const boundary=frame>=second&&frame<third?group(s.distinction,
   text(960,856,'Authentic chip ≠ approved payment',55,AMBER,800,'middle')):'';
 const chain=frame>=third?group(s.chain,
   text(960,735,'A chain of signed certificates',44,WHITE,750,'middle')+
   certificate(BOXES.ca,'CA public key','key')+
   group(reveal(third+step),certificate(BOXES.issuer,'Issuer certificate','certificate')+rail(ROUTES.caIssuer,CY,1,caFlow))+
   group(reveal(third+2*step),certificate(BOXES.chip,'Chip certificate','chip')+rail(ROUTES.issuerChip,CY,1,issuerFlow))):'';
 const rsa=group(s.rsa,rsaInsight());
 return `<svg xmlns="http://www.w3.org/2000/svg" width="1920" height="1080" viewBox="0 0 1920 1080" font-family="${AT_PREMIUM_FONT}">${content}${boundary}${chain}${rsa}</svg>`;
}
