import {ease} from './shot04Timing.ts';

const lessons: ReadonlyArray<{verifier:string;title:string;description:string;warm?:boolean}> = [
 {verifier:'Certificate trust established',title:'A trusted public key',description:'The next step is proof of possession.'},
 {verifier:'The secret is not shared',title:'Protected signing key',description:'The chip can sign without exposing its key.',warm:true},
 {verifier:'Verify signature',title:'Sign here. Verify there.',description:'Only the signed proof crosses the boundary.'},
 {verifier:'Public keys only',title:'One verifier, many cards',description:'Each card retains its own signing secret.'},
 {verifier:'Check the signed proof',title:'Fresh challenge',description:'The chip signs the relevant fresh data.'},
 {verifier:'Check the signature and freshness',title:'Old response ≠ fresh proof',description:'A proof must match this interaction.',warm:true},
 {verifier:'Verify with the trusted public key',title:'Authenticity ≠ Confidentiality',description:'Signing proves authenticity. Encryption protects contents.'},
];
export function lesson(phase:number){
 const result=lessons[phase];
 if(!result)throw Error('INVALID_PHASE');
 return result;
}
export function routes(phase:number,clock:number){
 const proof=(label:string,y:number,progress:number)=>({direction:'right' as const,y,label,progress:ease(progress)});
 switch(phase){
  case 2:return [proof('Signature',445,clock)];
  case 3:return [proof('Public proof',445,clock)];
  case 4:case 5:return [{direction:'left' as const,y:390,label:phase===5?'New challenge':'Challenge',progress:ease(Math.min(1,clock*2))},proof('Signed proof',518,Math.max(0,clock*2-1))];
  case 6:return [proof('Signature',445,1)];
  default:return [];
 }
}
