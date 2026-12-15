// Reviewed, deterministic SVG material primitives. No remote images or runtime APIs.
// V1 color tokens calibrated against the Director's SHOT03 premium reference.
export const AT_PREMIUM_PALETTE={
 background:'#000911',highlight:'#143243',body:'#03121D',base:'#03151F',
 cyan:'#27DCE7',mint:'#20E6E7',amber:'#FFD078',white:'#F5FAFC',muted:'#BCD3E4'
} as const;
export const AT_PREMIUM_FONT='Manrope Variable';
export const AT_PREMIUM_BACKGROUND='radial-gradient(ellipse at 24% 43%,#0B2634 0%,#04131E 25%,#000911 57%,#00060B 100%)';
export const AT_PREMIUM_GLASS_DEFS=`<defs>
 <linearGradient id="at-glass-body" x1="0%" y1="0%" x2="78%" y2="100%"><stop stop-color="#143243"/><stop offset=".22" stop-color="#0B2433"/><stop offset=".59" stop-color="#03121D"/><stop offset="1" stop-color="#03151F"/></linearGradient>
 <linearGradient id="at-glass-edge" x1="0%" y1="0%" x2="100%" y2="100%"><stop stop-color="#DAF6FF" stop-opacity=".95"/><stop offset=".25" stop-color="#75ADC3" stop-opacity=".68"/><stop offset=".62" stop-color="#27DCE7" stop-opacity=".42"/><stop offset="1" stop-color="#35F0F6" stop-opacity=".93"/></linearGradient>
 <linearGradient id="at-glass-highlight" x1="0%" y1="0%" x2="100%" y2="0%"><stop stop-color="#A9E9F7" stop-opacity="0"/><stop offset=".2" stop-color="#C8F6FF" stop-opacity=".72"/><stop offset=".57" stop-color="#49DCE8" stop-opacity=".30"/><stop offset="1" stop-color="#49DCE8" stop-opacity="0"/></linearGradient>
 <linearGradient id="at-glass-lowlight" x1="0%" y1="0%" x2="100%" y2="0%"><stop stop-color="#1C8196" stop-opacity="0"/><stop offset=".55" stop-color="#38E9F5" stop-opacity=".2"/><stop offset=".8" stop-color="#42F4F7" stop-opacity=".8"/><stop offset="1" stop-color="#42F4F7" stop-opacity="0"/></linearGradient>
 <linearGradient id="at-warm-pill" x1="0%" y1="0%" x2="0%" y2="100%"><stop stop-color="#303A36"/><stop offset=".4" stop-color="#17282B"/><stop offset="1" stop-color="#172126"/></linearGradient>
 <filter id="at-glass-soft-edge" x="-20%" y="-30%" width="140%" height="160%" color-interpolation-filters="sRGB"><feGaussianBlur stdDeviation="3.2"/></filter>
 <filter id="at-glass-shadow" x="-20%" y="-30%" width="140%" height="160%" color-interpolation-filters="sRGB"><feGaussianBlur stdDeviation="9"/></filter>
 </defs>`;
type Box={x:number;y:number;w:number;h:number};
export function premiumText(x:number,y:number,value:string,size=36,color:string=AT_PREMIUM_PALETTE.white,weight=650,anchor='start'){
 const tracking=size>=48?-.9:size>=36?-.42:0;
 return `<text x="${x}" y="${y}" fill="${color}" font-size="${size}" font-weight="${Math.min(800,weight)}" letter-spacing="${tracking}" text-anchor="${anchor}">${value}</text>`;
}
export function glassPanel(b:Box,radius:number){
 const {x,y,w,h}=b,r=radius;
 return `<g data-material="at-premium-glass-v1">
 <rect x="${x+4}" y="${y+9}" width="${w-8}" height="${h}" rx="${r}" fill="#00060D" opacity=".8" filter="url(#at-glass-shadow)"/>
 <rect x="${x}" y="${y}" width="${w}" height="${h}" rx="${r}" fill="none" stroke="#27DCE7" stroke-width="4" opacity=".21" filter="url(#at-glass-soft-edge)"/>
 <rect x="${x}" y="${y}" width="${w}" height="${h}" rx="${r}" fill="url(#at-glass-body)" stroke="url(#at-glass-edge)" stroke-width="2.1"/>
 <rect x="${x+4}" y="${y+4}" width="${w-8}" height="${h-8}" rx="${r-4}" fill="none" stroke="#C1EFFF" stroke-opacity=".065" stroke-width="1"/>
 <path d="M${x+r+2} ${y+1.5}H${x+w-r-2}" stroke="url(#at-glass-highlight)" stroke-width="2.2" stroke-linecap="round"/>
 <path d="M${x+r+2} ${y+h-1.5}H${x+w-r-2}" stroke="url(#at-glass-lowlight)" stroke-width="2.3" stroke-linecap="round"/>
 </g>`;
}
export function premiumAmberPill(x:number,y:number,w:number,h:number){
 return `<rect x="${x}" y="${y}" width="${w}" height="${h}" rx="${h/2}" fill="url(#at-warm-pill)" stroke="#DDB26C" stroke-opacity=".65" stroke-width="1.5"/>`;
}
type Icon='key'|'certificate'|'chip';
const paths:Record<Icon,string>={
 key:'M21 27a12 12 0 1 1 8 8L12 52H4v-8l6-6h7v-7l4-4z M35 14a3 3 0 1 0 0 6a3 3 0 1 0 0-6',
 certificate:'M9 5H34L47 18V49H9Z M34 5V18H47 M17 25H36 M17 33H30 M17 41H26 M35 43l6-3 6 3 1 6-4 5-6 0-4-5z M37 54l-2 7 6-3 6 3-2-7',
 chip:'M16 16H48V48H16Z M24 16V7 M32 16V7 M40 16V7 M24 48V57 M32 48V57 M40 48V57 M16 24H7 M16 32H7 M16 40H7 M48 24H57 M48 32H57 M48 40H57 M24 24H40V40H24Z'
};
export function premiumIcon(kind:Icon,x:number,y:number,size:number){
 return `<g data-icon="${kind}" transform="translate(${x} ${y}) scale(${size/64})" fill="none" stroke="#78EAF0" stroke-width="2.7" stroke-linecap="round" stroke-linejoin="round"><path d="${paths[kind]}"/></g>`;
}
export function glassCertificate(b:Box,label:string,kind:Icon){
 return glassPanel(b,32)+premiumIcon(kind,b.x+32,b.y+30,64)+
 `<path d="M${b.x+121} ${b.y+29}V${b.y+b.h-29}" stroke="#79B4C7" stroke-opacity=".38" stroke-width="1.4"/>`+
 premiumText(b.x+143,b.y+76,label,35,AT_PREMIUM_PALETTE.white,720);
}
