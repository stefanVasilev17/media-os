import {IDS,LEAD,ease,shot03State,type Timeline} from './shot03Timing.ts';
import {AT_PREMIUM_PALETTE,AT_PREMIUM_FONT,AT_PREMIUM_GLASS_DEFS,premiumText as text,glassPanel,glassCertificate,premiumAmberPill,premiumIcon} from '../../components/architectural-thinking/ATPremiumGlassV1.ts';

// V4 candidate: reference-inspired technical hardware, finite energy flow and RSA insight.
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
// Scoped materials: never change the shared V1 library or other episode visuals.
const V4_DEFS=`<defs>
 <linearGradient id="s03v4-bezel" x1="0%" y1="0%" x2="100%" y2="100%"><stop stop-color="#B9D8E5"/><stop offset=".15" stop-color="#427D98"/><stop offset=".43" stop-color="#173348"/><stop offset=".77" stop-color="#244B62"/><stop offset="1" stop-color="#5DD9E8"/></linearGradient>
 <linearGradient id="s03v4-header" x1="0%" y1="0%" x2="100%" y2="100%"><stop stop-color="#234B60"/><stop offset=".55" stop-color="#102D40"/><stop offset="1" stop-color="#061723"/></linearGradient>
 <linearGradient id="s03v4-stream" x1="0%" y1="0%" x2="100%" y2="0%"><stop stop-color="#27DCE7" stop-opacity=".18"/><stop offset=".45" stop-color="#27DCE7" stop-opacity=".52"/><stop offset="1" stop-color="#A5FBFF"/></linearGradient>
 <linearGradient id="s03v4-gold-edge" x1="0%" y1="0%" x2="100%" y2="100%"><stop stop-color="#FFF1C6"/><stop offset=".4" stop-color="#D7A052"/><stop offset=".8" stop-color="#8F602D"/><stop offset="1" stop-color="#FFD078"/></linearGradient>
 <linearGradient id="s03v4-gold-body" x1="0%" y1="0%" x2="0%" y2="100%"><stop stop-color="#34352D"/><stop offset=".42" stop-color="#18262C"/><stop offset="1" stop-color="#0A1720"/></linearGradient>
 <radialGradient id="s03v4-core"><stop stop-color="#176379" stop-opacity=".75"/><stop offset="1" stop-color="#071E2B"/></radialGradient>
 <filter id="s03v4-bloom" x="-45%" y="-100%" width="190%" height="300%" color-interpolation-filters="sRGB"><feGaussianBlur stdDeviation="5"/></filter>
 <pattern id="s03v4-microgrid" width="9" height="9" patternUnits="userSpaceOnUse"><path d="M0 9L9 0" stroke="#8BC0D4" stroke-opacity=".12" stroke-width=".7"/></pattern>
 </defs>`;
function rail(route:readonly (readonly [number,number])[],color:string,alpha:number,clock:number){
 // The center rail is the single semantic route; the two tapered filaments
 // are a visual material treatment, not additional paths or messages.
 const [x,y]=route[0], [end,ey]=route[route.length-1],w=end-x;
 const d=`M${x} ${y}H${end-5}`;
 const wave=clock>0&&clock<1?Math.sin(Math.PI*clock):0;
 const amp=(w>200?24:12)*(1+.18*wave);
 const top=`M${x+2} ${y-amp} C${x+w*.37} ${y-amp*1.25} ${x+w*.52} ${y-3} ${end-12} ${ey}`;
 const bottom=`M${x+2} ${y+amp} C${x+w*.37} ${y+amp*1.25} ${x+w*.52} ${y+3} ${end-12} ${ey}`;
 const arrow=`M${end-26} ${ey-12} L${end-3} ${ey} L${end-26} ${ey+12} L${end-19} ${ey} Z`;
 let result=`<g data-flow="s03v4-energy-rail"><path d="${d}" fill="none" stroke="${color}" stroke-width="8" opacity=".23" filter="url(#s03v4-bloom)"/>
 <path d="${top}" fill="none" stroke="url(#s03v4-stream)" stroke-width="2.5" opacity=".82"/>
 <path d="${bottom}" fill="none" stroke="url(#s03v4-stream)" stroke-width="1.8" opacity=".62"/>
 <path d="${d}" fill="none" stroke="${color}" stroke-width="8" opacity=".07" stroke-linecap="round"/>
 <path d="${d}" fill="none" stroke="${color}" stroke-width="2.8" opacity=".78" stroke-linecap="round"/>
 <path d="${arrow}" fill="${color}" opacity=".4" filter="url(#s03v4-bloom)"/>
 <path d="${arrow}" fill="#B0FAFF" stroke="${color}" stroke-width=".8"/></g>`;
 // A finite moving highlight follows the existing cue-controlled packet.
 // No repeat, no wall clock, and no movement after the packet has arrived.
 if(clock>0&&clock<1){const [px,py]=routePoint(route,clock),tail=Math.max(x,px-60);
  result+=`<path data-flow-packet="trail" d="M${tail} ${py}H${px}" stroke="${color}" stroke-width="6" stroke-linecap="round" opacity=".76"/><circle cx="${px}" cy="${py}" r="10" fill="${color}" opacity=".27" filter="url(#s03v4-bloom)"/><circle cx="${px}" cy="${py}" r="4.5" fill="#E3FFFF"/>`;
 }
 return group(alpha,result);
}
function terminalChassis(){
 return glassPanel(BOXES.terminal,46)+`<g data-terminal="s03v4-technical-chassis">
 <path d="M1027 266H1773L1814 307V572L1773 614H1027L986 573V307Z" fill="none" stroke="url(#s03v4-bezel)" stroke-width="5" stroke-linejoin="round"/>
 <path d="M1036 278H1763L1802 316V562L1763 602H1036L998 563V316Z" fill="none" stroke="#62C9DB" stroke-opacity=".42" stroke-width="1.5"/>
 <path d="M1048 285H1753L1791 321V350L1767 366H1033L1010 344V321Z" fill="url(#s03v4-header)" stroke="#54889D" stroke-opacity=".55" stroke-width="1.3"/>
 <path d="M1056 289H1550" stroke="url(#at-glass-highlight)" stroke-width="2.5"/>
 <path d="M1733 385H1787V513H1733Z" fill="url(#s03v4-microgrid)" opacity=".65"/>
 <path d="M1035 592H1235" stroke="#40E7EF" stroke-opacity=".76" stroke-width="3.5" stroke-linecap="round"/>
 <path d="M1035 592H1235" stroke="#40E7EF" stroke-opacity=".35" stroke-width="8" filter="url(#s03v4-bloom)"/>
 <path d="M1696 591l12 -8h13l-12 8z M1720 591l12 -8h13l-12 8z M1744 591l12 -8h13l-12 8z" fill="#4C8598" opacity=".65"/>
 </g>`+text(1400,333,'Payment terminal',48,WHITE,780,'middle');
}
function terminalLocal(){
 return `<g data-terminal="s03v4-verification-module">
 <rect x="1038" y="389" width="143" height="126" rx="23" fill="url(#s03v4-core)" stroke="#3D9BAC" stroke-width="1.6"/>
 <rect x="1044" y="395" width="131" height="114" rx="18" fill="url(#s03v4-microgrid)" opacity=".75"/>
 ${premiumIcon('chip',1066,407,88)}
 <rect x="1090" y="431" width="39" height="39" rx="4" fill="#0B3441"/>
 <path d="M1097 450l9 9 17-19" fill="none" stroke="#9AFAFF" stroke-width="4.5" stroke-linecap="round" stroke-linejoin="round"/>
 <path d="M1200 390V514" stroke="#62C9DB" stroke-opacity=".48" stroke-width="1.8"/>
 <path d="M1690 310h7m11 0h7m11 0h7" stroke="#75F7FC" stroke-width="5" stroke-linecap="round"/>
 </g>`+text(1488,440,'Local chip check',52,MINT,800,'middle')+
 text(1488,497,'No bank call for this check',34,MUTED,600,'middle');
}
function rsaInsight(){
 const d='M505 949H1415L1453 989L1415 1029H505L467 989Z';
 return `<g data-insight="s03v4-rsa">
 <path d="M160 989H441M1479 989H1760" stroke="url(#at-glass-highlight)" stroke-width="1.3" opacity=".45"/>
 <path d="${d}" fill="none" stroke="#FFD078" stroke-width="5" opacity=".30" filter="url(#s03v4-bloom)"/>
 <path d="${d}" fill="url(#s03v4-gold-body)" stroke="url(#s03v4-gold-edge)" stroke-width="2.1"/>
 <path d="M513 955H1407L1441 989L1407 1023H513L479 989Z" fill="none" stroke="#FFD078" stroke-opacity=".16" stroke-width="1"/>
 <path d="M455 970l-17 19 17 19M1465 970l17 19-17 19" stroke="#FFD078" stroke-width="1.8" stroke-opacity=".72" fill="none"/>
 <path d="M640 1028H1280" stroke="#FFD078" stroke-width="3" opacity=".38" filter="url(#s03v4-bloom)"/>
 </g>`+text(960,1003,'RSA can verify certificate signatures',39,AMBER,750,'middle');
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
 // Persistent top architecture: original 3D card and improved terminal chassis.
 const content=group(opening,
   text(960,129,'How the terminal trusts a chip',68,WHITE,800,'middle')+
   `<path d="M620 161H1300" stroke="url(#at-glass-highlight)" stroke-width="2.6"/>`+
   text(380,665,'EMV card',42,WHITE,750,'middle')+
   terminalChassis()+
   local+
   group(s.chain,premiumAmberPill(1080,531,640,62)+text(1400,574,'Payment approval is separate',33,AMBER,740,'middle')));
 // The boundary lesson is replaced by the trust chain, not stacked beneath it.
 const boundary=frame>=second&&frame<third?group(s.distinction,
   text(960,856,'Authentic chip ≠ approved payment',55,AMBER,800,'middle')):'';
 const chain=frame>=third?group(s.chain,
   text(960,735,'A chain of signed certificates',44,WHITE,750,'middle')+
   glassCertificate(BOXES.ca,'CA public key','key')+
   group(reveal(third+step),glassCertificate(BOXES.issuer,'Issuer certificate','certificate')+rail(ROUTES.caIssuer,CY,1,caFlow))+
   group(reveal(third+2*step),glassCertificate(BOXES.chip,'Chip certificate','chip')+rail(ROUTES.issuerChip,CY,1,issuerFlow))):'';
 const rsa=group(s.rsa,rsaInsight());
 return `<svg xmlns="http://www.w3.org/2000/svg" width="1920" height="1080" viewBox="0 0 1920 1080" font-family="${AT_PREMIUM_FONT}">${AT_PREMIUM_GLASS_DEFS}${V4_DEFS}${content}${boundary}${chain}${rsa}</svg>`;
}
