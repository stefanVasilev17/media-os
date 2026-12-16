import {AT_PREMIUM_PALETTE,AT_PREMIUM_FONT,premiumText as text,premiumIcon} from '../../components/architectural-thinking/ATPremiumGlassV1.ts';
import {shot04State,ease,type Timeline} from './shot04Timing.ts';

const {cyan:CY,amber:AMBER,white:WHITE,muted:MUTED}=AT_PREMIUM_PALETTE;
const PANEL='#0C1B26',HEADER='#203747',BORDER='#8296A3',ARROW='#DCE7EE';
export const BOXES={card:{x:100,y:260,w:560,h:360},terminal:{x:980,y:260,w:840,h:360},
 protectedChip:{x:100,y:724,w:560,h:202},explanation:{x:730,y:724,w:1090,h:202}} as const;
const group=(alpha:number,markup:string)=>alpha<=0?'':'<g opacity="'+alpha+'">'+markup+'</g>';
const icon=(kind:'key'|'certificate'|'chip',x:number,y:number,size:number)=>premiumIcon(kind,x,y,size).replace('#78EAF0',ARROW);
function chassis(){
 return '<rect x="980" y="260" width="840" height="360" rx="24" fill="'+PANEL+'"/>'+
 '<path d="M1004 260H1796Q1820 260 1820 284V361H980V284Q980 260 1004 260Z" fill="'+HEADER+'"/>'+
 '<rect x="980" y="260" width="840" height="360" rx="24" fill="none" stroke="'+BORDER+'" stroke-width="2.5"/>'+
 '<path d="M981 361H1819" stroke="#536976" stroke-width="1.5"/>'+text(1400,333,'Payment terminal',48,WHITE,780,'middle');
}
function protectedChip(){
 return '<g data-boundary="secure-chip"><path d="M148 620V724" stroke="#8296A3" stroke-width="2" stroke-dasharray="6 7"/>'+
 '<rect x="100" y="724" width="560" height="202" rx="20" fill="'+PANEL+'" stroke="#8E7955" stroke-width="2.5"/>'+
 text(132,768,'Inside the secure chip',33,MUTED,700)+
 icon('key',130,794,70)+text(222,840,'Private key',43,AMBER,780)+text(222,891,'Never leaves the chip',32,MUTED,650)+'</g>';
}
function arrow(direction:'right'|'left',y:number,label:string,clock:number){
 const start=direction==='right'?675:965,end=direction==='right'?965:675,head=direction==='right'?end-20:end+20;
 const x=Math.max(Math.min(start,head),Math.min(Math.max(start,head),start+(head-start)*ease(clock)));
 const tail=direction==='right'?Math.max(start,x-34):Math.min(start,x+34);
 return '<g data-route="'+direction+'"><path d="M'+start+' '+y+'H'+head+'" fill="none" stroke="'+ARROW+'" stroke-width="4"/>'+
 '<path d="M'+head+' '+(y-10)+'L'+end+' '+y+'L'+head+' '+(y+10)+'Z" fill="'+ARROW+'"/>'+
 text(820,y-22,label,30,WHITE,720,'middle')+
 (clock>0&&clock<1?'<path data-packet="public-data" d="M'+tail+' '+y+'H'+x+'" stroke="'+CY+'" stroke-width="4"/>':'')+'</g>';
}
function terminal(title:string,sub:string,detail:string){
 return icon('key',1039,403,90)+
 '<path d="M1160 391V548" stroke="#607682" stroke-width="1.8"/>'+
 text(1480,439,title,43,CY,790,'middle')+text(1480,491,sub,33,WHITE,650,'middle')+
 text(1480,557,detail,30,MUTED,650,'middle');
}
function registry(){
 return text(1035,410,'Public keys only',35,CY,760)+
 ['Card A','Card B','Card C'].map((name,i)=>{
 const y=455+i*53;
 return '<path d="M1036 '+(y+16)+'H1760" stroke="#536976" stroke-width="1"/>'+
 icon('certificate',1045,y-31,40)+text(1108,y,name,34,WHITE,700)+text(1705,y,'Verified',31,CY,720,'end')+
 '<path d="M1720 '+(y-12)+'l8 8 15-18" fill="none" stroke="'+CY+'" stroke-width="3.5" stroke-linecap="round"/>';
 }).join('');
}
function explanation(title:string,detail:string,color:string=WHITE){
 return '<g data-explanation="single"><path d="M730 724H1820" stroke="#536976" stroke-width="1.5"/>'+
 text(758,790,title,43,color,780)+text(758,851,detail,35,MUTED,650)+'</g>';
}
function separation(){
 return '<g data-explanation="separate-jobs"><path d="M730 724H1820M1268 748V907" fill="none" stroke="#607682" stroke-width="1.7"/>'+
 icon('certificate',760,755,55)+text(835,790,'Authenticity',41,CY,780)+text(760,858,'Sign &amp; verify',36,WHITE,700)+
 icon('key',1300,755,55)+text(1375,790,'Confidentiality',41,AMBER,780)+text(1300,858,'Encrypt contents',36,WHITE,700)+'</g>';
}
function phaseMarkup(phase:number,clock:number){
 switch(phase){
 case 0:return terminal('Trusted chip','Certificate trust established','Representative RSA design')+
  explanation('A trusted public key','The next step is proof of possession.');
 case 1:return terminal('Trusted chip','Certificate trust established','The secret is not shared')+
  explanation('Protected signing key','The chip can sign without exposing its key.',AMBER);
 case 2:return terminal('Verify signature','Corresponding public key','No private key in the terminal')+
  arrow('right',440,'Signature',clock)+explanation('Sign here. Verify there.','Only the signed proof crosses the boundary.',CY);
 case 3:return registry()+arrow('right',440,'Public proof',clock)+
  explanation('One verifier, many cards','Each card retains its own signing secret.',CY);
 case 4:return terminal('Fresh challenge','Verify the signed proof','Use the trusted public key')+
  arrow('left',410,'Challenge',Math.min(1,clock*2))+
  arrow('right',535,'Signed proof',Math.max(0,clock*2-1))+
  explanation('New interaction, new proof','The chip signs the relevant fresh data.',CY);
 case 5:return terminal('Fresh challenge','Check the signature','A previous proof is not fresh')+
  arrow('left',410,'New challenge',Math.min(1,clock*2))+
  arrow('right',535,'Signed proof',Math.max(0,clock*2-1))+
  explanation('Old response ≠ fresh proof','A proof must match this interaction.',AMBER);
 case 6:return terminal('Verify signature','Trusted public key','Signing is not purchase encryption')+
  arrow('right',440,'Signature',1)+separation();
 default:throw Error('INVALID_PHASE');
 }
}
export function architectureMarkup(frame:number,t:Timeline){
 const s=shot04State(frame,t);
 // Only a finite content transition. The physical card, terminal and their labels stay anchored.
 const old=s.phase>0?group(1-ease(s.blend*2),phaseMarkup(s.phase-1,1)):'';
 const now=group(s.phase===0?1:ease(s.blend*2-1),phaseMarkup(s.phase,s.clock));
 return '<svg xmlns="http://www.w3.org/2000/svg" width="1920" height="1080" viewBox="0 0 1920 1080" font-family="'+AT_PREMIUM_FONT+'">'+
 text(960,129,'Signing without sharing the secret',64,WHITE,800,'middle')+
 text(380,665,'EMV card',42,WHITE,750,'middle')+chassis()+group(s.key,protectedChip())+old+now+
 '</svg>';
}
