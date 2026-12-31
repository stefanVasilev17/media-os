import * as T from 'three';
/** Camera-like finishing using three core only: depth of field, bloom, lens fringe, film curve, grain. */
const VS = 'varying vec2 u;void main(){u=uv;gl_Position=vec4(position.xy,0.,1.);}';
const mk = (fs: string, uniforms: Record<string, T.IUniform>) => new T.ShaderMaterial({vertexShader: VS, fragmentShader: 'varying vec2 u;' + fs, uniforms, depthTest: false, depthWrite: false, toneMapped: false});
export type Look = {focus: number; aperture: number; bloom: number; exposure: number; flash: number; flashColor: string; fringe: number; fade: number};
export class Post {
  rt: T.WebGLRenderTarget; dof: T.WebGLRenderTarget; down: T.WebGLRenderTarget[] = []; up: T.WebGLRenderTarget[] = [];
  cam = new T.OrthographicCamera(-1, 1, 1, -1, 0, 1); quad = new T.Mesh(new T.PlaneGeometry(2, 2)); scene = new T.Scene();
  mDof; mDown; mUp; mOut;
  constructor(public r: T.WebGLRenderer, w: number, h: number) {
    const o = {type: T.HalfFloatType, minFilter: T.LinearFilter, magFilter: T.LinearFilter};
    this.rt = new T.WebGLRenderTarget(w, h, {...o, samples: 4, depthTexture: new T.DepthTexture(w, h)});
    this.dof = new T.WebGLRenderTarget(w, h, {...o, depthBuffer: false});
    for (let i = 1; i <= 6; i++) {const s = [Math.ceil(w / 2 ** i), Math.ceil(h / 2 ** i)] as const; this.down.push(new T.WebGLRenderTarget(...s, {...o, depthBuffer: false})); this.up.push(new T.WebGLRenderTarget(...s, {...o, depthBuffer: false}));}
    this.quad.frustumCulled = false; this.scene.add(this.quad);
    this.mDof = mk(`uniform sampler2D t,d;uniform vec2 px;uniform float near,far,focus,ap;
      float z(vec2 p){float x=texture2D(d,p).x*2.-1.;return 2.*near*far/(far+near-x*(far-near));}
      float coc(float q){return clamp(abs(q-focus)/q*ap,0.,20.);}
      void main(){float zc=z(u),c=coc(zc);vec3 s=min(texture2D(t,u).rgb,vec3(30.));float n=1.;
      for(int i=1;i<26;i++){float r=sqrt(float(i)/26.)*20.,a=float(i)*2.39996;vec2 q=u+vec2(cos(a),sin(a))*r*px;float zs=z(q),cs=coc(zs);if(zs>zc)cs=min(cs,c*2.);float w=smoothstep(r-1.5,r+1.5,cs);s+=min(texture2D(t,q).rgb,vec3(30.))*w;n+=w;}
      gl_FragColor=vec4(s/n,1.);}`, {t: {value: null}, d: {value: this.rt.depthTexture}, px: {value: new T.Vector2(1 / w, 1 / h)}, near: {value: .1}, far: {value: 400}, focus: {value: 10}, ap: {value: 20}});
    this.mDown = mk(`uniform sampler2D t;uniform vec2 px;uniform float th;void main(){vec3 s=vec3(0.);for(int x=-1;x<=1;x++)for(int y=-1;y<=1;y++)s+=min(texture2D(t,u+vec2(x,y)*px).rgb,vec3(14.));s/=9.;if(th>0.){float l=max(s.r,max(s.g,s.b));s*=smoothstep(th,th*2.4,l);}gl_FragColor=vec4(s,1.);}`, {t: {value: null}, px: {value: new T.Vector2()}, th: {value: 0}});
    this.mUp = mk(`uniform sampler2D t,b;uniform vec2 px;void main(){vec3 s=vec3(0.);for(int x=-1;x<=1;x++)for(int y=-1;y<=1;y++)s+=texture2D(t,u+vec2(x,y)*px).rgb;gl_FragColor=vec4(texture2D(b,u).rgb+s/9.*.86,1.);}`, {t: {value: null}, b: {value: null}, px: {value: new T.Vector2()}});
    this.mOut = mk(`uniform sampler2D t,b;uniform float bl,ex,fl,fr,sd,fd;uniform vec3 fc;
      vec3 aces(vec3 x){return clamp((x*(2.51*x+.03))/(x*(2.43*x+.59)+.14),0.,1.);}
      float h(vec2 p){vec3 q=fract(vec3(p.xyx)*.1031+sd);q+=dot(q,q.yzx+33.33);return fract((q.x+q.y)*q.z);}
      void main(){vec2 c=u-.5;float r=dot(c,c);vec2 o=c*r*fr;vec3 k=vec3(texture2D(t,u-o).r,texture2D(t,u).g,texture2D(t,u+o).b)+texture2D(b,u).rgb*bl;
      k=k*ex*(1.-r*1.05)+fc*fl*(.12+exp(-r*9.)*1.5);k=aces(k*.82)*fd;k=mix(k*12.92,1.055*pow(max(k,vec3(1e-5)),vec3(1./2.4))-.055,step(.0031308,k));k+=(h(gl_FragCoord.xy)-.5)*.022;gl_FragColor=vec4(k,1.);}`,
      {t: {value: null}, b: {value: null}, bl: {value: .1}, ex: {value: 1}, fl: {value: 0}, fr: {value: .01}, sd: {value: 0}, fd: {value: 1}, fc: {value: new T.Color()}});
  }
  private pass(m: T.ShaderMaterial, to: T.WebGLRenderTarget | null) {this.quad.material = m; this.r.setRenderTarget(to); this.r.render(this.scene, this.cam);}
  render(scene: T.Scene, cam: T.PerspectiveCamera, l: Look, frame: number) {
    this.r.setRenderTarget(this.rt); this.r.clear(); this.r.render(scene, cam);
    const d = this.mDof.uniforms; d.t.value = this.rt.texture; d.near.value = cam.near; d.far.value = cam.far; d.focus.value = l.focus; d.ap.value = l.aperture; this.pass(this.mDof, this.dof);
    let src = this.dof;
    this.down.forEach((x, i) => {const q = this.mDown.uniforms; q.t.value = src.texture; q.px.value.set(1 / src.width, 1 / src.height); q.th.value = i ? 0 : .7; this.pass(this.mDown, x); src = x;});
    for (let i = this.down.length - 2; i >= 0; i--) {const q = this.mUp.uniforms; q.t.value = src.texture; q.b.value = this.down[i].texture; q.px.value.set(1 / src.width, 1 / src.height); this.pass(this.mUp, this.up[i]); src = this.up[i];}
    const o = this.mOut.uniforms; o.t.value = this.dof.texture; o.b.value = src.texture; o.bl.value = l.bloom * .32; o.ex.value = l.exposure; o.fl.value = l.flash * .45; o.fc.value.set(l.flashColor); o.fr.value = l.fringe * .25; o.sd.value = (frame * .137) % 1; o.fd.value = l.fade; this.pass(this.mOut, null);
  }
}
