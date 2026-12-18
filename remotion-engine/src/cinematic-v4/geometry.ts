export type Vec = [number, number, number];
export type Role = 'metal'|'dark'|'edge'|'glass'|'cyan'|'violet'|'gold'|'ink'|'state';
export type Part = {shape:'box'|'cylinder'|'sphere'|'segment'|'ring'|'shield'; p:Vec; s:Vec; r?:Vec; role:Role; motion?:'slide'|'turn'|'pulse'; end?:Vec};
export type AssetState = 'quiet'|'active'|'success'|'waiting'|'failure';
export const colors:Record<AssetState,string>={quiet:'#45616e',active:'#27dce7',success:'#67df9a',waiting:'#ffd078',failure:'#ff766e'};
const box=(p:Vec,s:Vec,role:Role='metal',r?:Vec,motion?:Part['motion']):Part=>({shape:'box',p,s,role,r,motion});
const cyl=(p:Vec,radius:number,height:number,role:Role='metal',r?:Vec,motion?:Part['motion']):Part=>({shape:'cylinder',p,s:[radius,height,radius],role,r,motion});
const ball=(p:Vec,radius:number,role:Role='state'):Part=>({shape:'sphere',p,s:[radius,radius,radius],role});
const line=(a:Vec,b:Vec,rad:number,role:Role='edge'):Part=>({shape:'segment',p:a,end:b,s:[rad,0,0],role});
const ring=(p:Vec,radius:number,thickness:number,role:Role='edge',r?:Vec):Part=>({shape:'ring',p,s:[radius,thickness,0],role,r});
const front:Vec=[Math.PI/2,0,0];
const bars=(n:number,make:(i:number)=>Part[])=>Array.from({length:n},(_,i)=>make(i)).flat();
const panel=(p:Vec,w:number,h:number,d=.13)=>[box(p,[w,h,d],'edge'),box([p[0],p[1],p[2]+d/2],[w-.09,h-.09,.06],'dark')];
const strip=(x:number,y:number,z:number,w:number,role:Role='state')=>box([x,y,z],[w,.055,.04],role);
const chip=(x:number,y:number,z:number)=>[box([x,y,z],[.56,.43,.12],'edge'),box([x,y,z+.08],[.43,.30,.06],'dark'),...bars(4,i=>[box([x-.20+i*.135,y-.24,z],[.035,.10,.045],'gold'),box([x-.20+i*.135,y+.24,z],[.035,.10,.045],'gold')])];
const document=(p:Vec,w:number,h:number,role:Role='edge')=>[box(p,[w,h,.11],role),...bars(3,i=>[strip(p[0],p[1]+h*.25-i*h*.23,p[2]+.07,w*.67,i===0?'cyan':'dark')])];
export const MODELS={
  'enterprise-server@4':()=>[
    box([0,0,0],[1.68,2.52,1.08],'metal'),box([0,0,.56],[1.48,2.32,.08],'dark'),
    ...bars(4,i=>[box([0,.85-i*.57,.66],[1.35,.49,.20],'dark'),
      ...bars(7,j=>[box([-.42+j*.105,.85-i*.57,.775],[.045,.30,.035],'ink')]),
      box([-.57,.85-i*.57,.78],[.036,.32,.035],'state'),ball([.51,.91-i*.57,.78],.037),ball([.51,.79-i*.57,.78],.03,'cyan')]),
    ...[-.65,.65].map(x=>box([x,-1.31,0],[.22,.13,.8],'edge')),
    ...bars(8,i=>[box([-.52+i*.15,1.27,0],[.06,.025,.78],'ink')])],
  'network-gateway@4':()=>[
    ...[-.95,.95].flatMap(x=>[box([x,0,0],[.35,2.4,.70],'metal'),box([x*.80,0,.15],[.045,2.05,.08],'violet')]),
    box([0,1.12,0],[2.25,.34,.70],'metal'),box([0,-1.16,0],[2.25,.23,.70],'metal'),
    ...bars(7,i=>[box([0,-1.025,-.27+i*.09],[1.48,.026,.035],'edge')]),
    line([0,-.15,1.5],[0,-.15,-1.4],.035,'state'),box([0,-.15,.42],[.34,.23,.35],'state',undefined,'slide')],
  'traffic-router@4':(route:0|1|2=0)=>[
    cyl([0,-.16,0],1.28,.32,'metal'),cyl([0,.02,0],1.23,.045,'dark'),cyl([0,.23,0],.34,.40,'metal'),
    cyl([0,.12,0],.35,.045,'state'),line([-1.24,.08,0],[-.32,.08,0],.044,'state'),
    ...[-.77,0,.77].flatMap((z,i)=>[line([.32,.08,0],[.69,.08,z],.035,i===route?'state':'edge'),line([.69,.08,z],[.98,.08,z],.035,i===route?'state':'edge'),cyl([.98,.09,z],.075,.07,i===route?'state':'edge')])],
  'database@1':()=>[
    ...bars(4,i=>[cyl([0,-.84+i*.54,0],.93,.46,'metal'),cyl([0,-.585+i*.54,0],.96,.045,'edge'),cyl([0,-.635+i*.54,0],.936,.035,'dark'),
      ball([.48,-.84+i*.54,.80],.045,i===2?'state':'cyan')]),cyl([0,1.06,0],.87,.035,'glass')],
  'memory-cache@1':()=>[
    box([0,0,0],[2.42,1.13,.14],'dark'),box([0,0,.085],[2.32,1.03,.04],'glass'),...[-.79,0,.79].flatMap(x=>chip(x,.08,.17)),
    ...bars(18,i=>[box([-1.10+i*.129,-.54,.12],[.045,.16,.07],'gold')]),
    ...bars(3,i=>[ball([-.79+i*.79,.42,.25],.044)])],
  'message-broker@1':()=>[
    ...[-.67,0,.67].flatMap(y=>[line([-1.22,y,.0],[1.22,y,0],.045,'edge'),box([-1.25,y,0],[.13,.37,.45],'metal'),box([1.25,y,0],[.13,.37,.45],'metal')]),
    ...bars(3,i=>bars(3,j=>[box([-.82+j*.63,.67-i*.67,.13],[.38,.36,.38],i===1&&j===1?'state':'glass',undefined,i===1&&j===1?'slide':undefined)])),
    ...[-1.28,1.28].flatMap(x=>[box([x,0,-.16],[.14,1.82,.18],'dark')])],
  'object-storage@1':()=>[
    box([0,0,-.10],[2.22,1.82,1.45],'edge'),box([0,0,.68],[2.08,1.67,.08],'dark'),
    ...[-.52,.52].flatMap(x=>[-.41,.41].flatMap(y=>[box([x,y,.77],[.90,.69,.19],'metal'),...document([x,y,.90],.59,.48,'glass')])),
    strip(0,-.98,.5,1.25,'state')],
  'dns-resolver@1':()=>[
    ring([-.54,.12,0],.82,.065,'edge'),ring([-.54,.12,0],.82,.045,'cyan',[0,Math.PI/2,0]),
    ring([-.54,.12,0],.82,.04,'edge',[Math.PI/2,0,0]),ring([-.54,.12,0],.52,.034,'edge',[0,0,0]),
    ball([-.54,.12,0],.74,'glass'),line([.20,.12,0],[.63,.12,0],.05,'state'),
    ...document([.98,.12,.02],.84,1.28,'edge'),ball([.98,-.53,.1],.055)],
  'network-firewall@1':()=>[
    ...bars(4,i=>bars(3,j=>[box([-0.80+j*.70+(i%2?.15:0),-.76+i*.48,0],[.62,.39,.45],'metal')])),
    {shape:'shield',p:[0,.13,.32],s:[.94,1.22,.13],role:'edge'},
    {shape:'shield',p:[0,.14,.44],s:[.76,.97,.14],role:'state'}],
  'rate-limiter@1':()=>[
    box([0,-.62,0],[2.54,.48,.78],'metal'),line([-1.28,-.62,.44],[1.28,-.62,.44],.05,'cyan'),
    cyl([0,.38,0],.83,.23,'edge',front),cyl([0,.38,.16],.72,.10,'dark',front),
    ...bars(9,i=>{const a=Math.PI*.20+i*Math.PI*.16;return[line([.59*Math.cos(a),.38+.59*Math.sin(a),.24],[.69*Math.cos(a),.38+.69*Math.sin(a),.24],.025,i>5?'gold':'edge')]}),
    line([0,.38,.26],[.41,.79,.26],.052,'state'),ball([0,.38,.27],.09,'edge')],
  'circuit-breaker@1':(open=true)=>[
    box([0,0,0],[2.40,.75,.80],'dark'),...[-.8,.8].flatMap(x=>[cyl([x,.40,0],.19,.25,'gold'),box([x,.08,0],[.48,.16,.28],'edge')]),
    line([-.8,.54,0],open?[.64,1.12,0]:[.8,.54,0],.075,'metal'),box(open?[.50,1.06,0]:[.50,.54,0],[.40,.22,.35],'dark',[0,0,open?.38:0]),ball([-.80,.54,0],.12,'state'),
    line([.8,.56,0],[.8,.88,0],.04,'edge')],
  'scheduler@1':()=>[
    cyl([-.45,.2,0],.92,.22,'edge',front),cyl([-.45,.2,.17],.80,.08,'dark',front),
    ...bars(12,i=>{const a=i*Math.PI/6;return[line([-.45+Math.sin(a)*.64,.2+Math.cos(a)*.64,.23],[-.45+Math.sin(a)*.73,.2+Math.cos(a)*.73,.23],.022,'edge')]}),
    line([-.45,.2,.27],[-.45,.72,.27],.037,'cyan'),line([-.45,.2,.27],[-.07,.03,.27],.045,'edge'),ball([-.45,.2,.3],.06),
    ...bars(3,i=>[box([.76,-.62+i*.47,.0],[.81,.32,.66],i===2?'state':'glass')])],
  'identity-provider@1':()=>[
    ...panel([0,0,0],2.20,1.54,.25),cyl([-.57,.30,.28],.23,.10,'edge',front),
    box([-.57,-.19,.28],[.72,.44,.12],'edge'),
    ...bars(3,i=>[strip(.48,.37-i*.32,.28,.69,i===0?'cyan':'edge')]),
    ring([.73,-.50,.35],.19,.035,'state'),line([.62,-.51,.36],[.70,-.60,.36],.035,'state'),line([.70,-.60,.36],[.85,-.40,.36],.035,'state')],
  'credential-vault@1':()=>[
    box([0,0,0],[1.90,1.87,1.24],'metal'),...panel([0,0,.68],1.72,1.69,.12),
    cyl([0,0,.85],.55,.14,'edge',front),cyl([0,0,.94],.42,.09,'dark',front),
    ...bars(6,i=>{const a=i*Math.PI/3;return[line([0,0,1.0],[.47*Math.cos(a),.47*Math.sin(a),1.0],.045,'metal')]}),
    cyl([0,0,1.03],.15,.09,'state',front),...[-.79,.79].flatMap(x=>[box([x,0,.79],[.13,1.36,.18],'edge')])],
  'payment-terminal@1':()=>[
    box([0,0,0],[1.42,2.23,.64],'metal'),box([0,.60,.37],[1.19,.78,.10],'dark'),box([0,.60,.45],[1.03,.60,.05],'glass'),strip(0,.70,.49,.69,'cyan'),
    ...bars(4,i=>bars(3,j=>[box([-.41+j*.41,.05-i*.30,.39],[.29,.22,.12],i===3&&j===2?'state':'edge')])),
    box([0,-1.05,.29],[.80,.065,.09],'ink')],
  'payment-card@1':()=>[
    box([0,0,0],[2.52,1.56,.14],'glass'),box([-.73,.06,.12],[.57,.45,.07],'gold'),
    ...bars(3,i=>[box([-.91+i*.18,.06,.17],[.022,.32,.025],'dark')]),
    ...bars(2,i=>[strip(.39,-.30-i*.20,.11,.86,'edge')]),
    ring([.80,.39,.12],.16,.024,'cyan'),ring([.80,.39,.12],.25,.025,'cyan')],
  'bank-issuer@1':()=>[
    box([0,-.98,0],[2.48,.20,1.32],'edge'),box([0,-.79,0],[2.26,.15,1.13],'metal'),box([0,.02,-.35],[2.04,1.35,.55],'dark'),
    ...[-.82,-.28,.28,.82].flatMap(x=>[cyl([x,-.06,.33],.14,1.32,'edge'),cyl([x,-.70,.33],.19,.10,'metal'),cyl([x,.60,.33],.19,.10,'metal')]),
    box([0,.74,0],[2.35,.20,1.10],'metal'),box([-.48,1.08,0],[1.25,.16,1.0],'edge',[0,0,.43]),box([.48,1.08,0],[1.25,.16,1.0],'edge',[0,0,-.43]),ball([0,.94,.62],.10,'cyan')],
  'transaction-ledger@1':()=>[
    box([0,0,-.12],[2.22,1.84,.24],'metal'),box([0,0,.03],[2.05,1.66,.08],'edge'),
    ...[-.49,.49].flatMap(x=>[box([x,0,.11],[.91,1.51,.07],'glass'),...bars(5,i=>[strip(x,.58-i*.27,.17,.67,i===2?'cyan':'edge')])]),
    box([0,0,.22],[.055,1.57,.055],'dark'),...bars(4,i=>[ring([0,.60-i*.39,.28],.095,.035,'metal',[0,Math.PI/2,0])])],
  'risk-engine@1':()=>[
    ...panel([-.38,0,0],1.65,1.87,.23),...bars(3,i=>[ball([-.94,.55-i*.46,.21],.072,i===1?'gold':'edge'),strip(-.29,.55-i*.46,.21,.78,i===1?'gold':'edge')]),
    ring([.57,.22,.53],.61,.093,'edge'),ring([.57,.22,.55],.48,.035,'state'),
    line([.97,-.20,.53],[1.43,-.68,.53],.10,'metal'),box([1.32,-.58,.53],[.26,.62,.27],'dark',[0,0,.77])],
  'monitoring-dashboard@1':()=>[
    ...panel([0,.20,0],2.55,1.58,.23),box([0,.20,.18],[2.36,1.38,.05],'glass'),
    ...bars(4,i=>[strip(0,-.35+i*.32,.23,2.08,'dark')]),
    ...bars(6,i=>{const y=[-.12,.06,-.06,.51,.29,.43,.64];return[line([-1.03+i*.34,y[i],.26],[-1.03+(i+1)*.34,y[i+1],.26],.029,'state')]}),
    box([0,-.81,0],[.34,.52,.30],'metal'),box([0,-1.11,.12],[1.35,.13,.80],'edge')],
  'container-orchestrator@1':()=>[
    box([0,-.58,0],[2.60,.14,1.54],'metal'),
    ...bars(3,i=>bars(2,j=>[box([-.82+i*.82,-.11,j===0?-.39:.39],[.72,.67,.67],i===1&&j===1?'glass':'metal'),
      ...bars(4,k=>[box([-.99+i*.82+k*.11,-.11,(j===0?-.39:.39)+.35],[.035,.48,.026],'dark')]),
      ball([-.82+i*.82,.24,j===0?-.39:.39],.035,i===1&&j===1?'state':'edge')])),
    cyl([0,.64,0],.29,.24,'edge'),cyl([0,.77,0],.23,.04,'state'),...[-.82,.82].flatMap(x=>[line([0,.63,0],[x,.63,0],.027,'edge'),line([x,.63,0],[x,.29,0],.027,'edge')])]
} satisfies Record<string,()=>Part[]>;
export type ModelId=keyof typeof MODELS;
export const MODEL_IDS=Object.keys(MODELS) as ModelId[];
