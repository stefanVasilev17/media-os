import {AM, camera, card, chip, cl, comet, cookie, cross, curve, dot, flat, flow, G, geo, io, K, lab, lock, mesh, mix, mk, P, path, plate, pop, record, rgba, ring, rr, server, ss, text, tick, world} from './kit';
import {scene} from './Stage';
const R = K.red, L = K.lime, C = K.cy, V = K.vi, DIM = '#4A5688';
const DEV = [[-200, -100, 'phone'], [200, -100, 'laptop'], [200, 90, 'tablet'], [-200, 90, 'a copy']] as const;
type Floors = {lockNew?: number; lockOpen?: number; code?: number; wave?: number; back?: number; top?: number; acc?: string; ripples?: number[]};
/** The account as three floors: login, open sessions, account. SHOT12 returns to it. */
export function floors(g: G, f: number, S: ReturnType<typeof mk>, o: Floors) {
  const {lockNew = 0, lockOpen = 0, code: two = 0, wave = 0, back = 0, top = 0, acc = C, ripples = []} = o;
  S.on(g, 2); plate(g, 760, 420, acc); text(g, 'Your account', 0, 0, 72, K.wh, 1, 800);
  S.on(g, 1); plate(g, 760, 420, wave > 0 ? L : V); const w = mix(-440, 440, wave);
  DEV.forEach(([x, y, n], i) => {const d = wave > 0 && x < w + 60, again = d && i < 3 && back > .3 + i * .22; cookie(g, x, y, 1.15, again ? L : d ? DIM : i === 3 ? R : L, d && !again ? .5 : 1, false); text(g, n, x - 75, y, 42, d && !again ? K.mu : K.wh, d && !again ? .6 : 1, 800, 'left');});
  if (wave > 0 && wave < 1) {g.fillStyle = rgba(L, .25); g.fillRect(w - 90, -208, 90, 416); g.fillStyle = L; g.fillRect(w, -208, 10, 416);}
  S.on(g, 0); plate(g, 760, 420, AM); if (top > 0) {g.fillStyle = rgba(AM, .16 * top); g.fillRect(-370, -200, 740, 400);}
  g.save(); rr(g, -380, -210, 760, 420, 46); g.clip(); ripples.forEach(t => {ring(g, -60, 0, t, AM, 460); ring(g, -60, 0, t - .2, AM, 460);}); g.restore();
  lock(g, -255, two > 0 ? -75 : 0, 2, AM, lockOpen); text(g, lockNew > .5 ? 'new password' : 'password', 75, two > 0 ? -75 : 0, 62, AM, 1, 800); if (two > 0) {text(g, '482 913', -255, 90, 52, AM, two, 800); text(g, 'phone code', 75, 90, 62, AM, two, 800);}
  flat(g);
}
export const FLOORS = mk(820, 235, .95, 235, -.42, 1.1);

/** SHOT03. The copy works on another floor than the password. */
export const Shot03GeneratedScene = scene('SHOT03', ({say}) => {
  const copies = say('copies your wristband'), put = say('They put the copy'), cont = say('on another continent'), noPw = say('The website does not ask'), noCd = say('It does not send a code'), sees = say('It sees a valid'), opens = say('opens the door');
  const change = say('you change your password'), ent = say('That changes what'), but = say('But the copy'), warn = say('That is why'), np = say('a new password and'), two = say('two factor authentication'), stop = say('do not stop'), cure = say('The cure is different'), cancel = say('cancel every wristband'), again = say('check everyone again'), rem = say('Remember that');
  const you = geo(8, 46), far = geo(134, -25), site: P = [715, 420];
  return {
    enter: [960, 470],
    views: [
      {from: 0, draw: (g, f) => {
        camera(g, f, [[0, 960, 505, 1.02]]); mesh(g, f, .6); const t = io(f, copies - 2, copies + 30), scan = cl((f - copies + 26) / 26); record(g, mix(960, 1380, t), 470, mix(1.25, .92, t), R, f, {who: 1, door: 1, a: t > 0 ? .55 + .35 * t : 0}); record(g, mix(960, 540, t), 470, mix(1.25, .92, t), L, f, {who: 1, door: 1});
        if (scan > 0 && scan < 1) {const x = mix(460, 1460, scan); g.fillStyle = rgba(R, .2); g.fillRect(x - 120, 180, 120, 580); g.fillStyle = R; g.fillRect(x, 180, 8, 580);} text(g, 'yours', 540, 760, 46, L, ss(f, copies + 20, copies + 32), 800); text(g, 'a copy', 1380, 760, 46, R, ss(f, copies + 24, copies + 36), 800);
      }},
      {from: put, at: [1380, 470], draw: (g, f) => {
        camera(g, f, [[put, 960, 500, 1.1], [cont - 4, 960, 490, 1, 34]]); world(g, f, 1, [[you[0], you[1], put - 10, L], [far[0], far[1], cont, R]]); const p1 = curve([you[0] - 10, you[1]], [site[0] + 130, site[1] - 40]), fly = curve(you, far, false, .5).map(([x, y], i): P => [x, y - 190 * Math.sin(Math.PI * i / 40)]), p2 = curve([far[0] - 20, far[1]], [site[0] + 130, site[1] + 30]);
        path(g, p1, 0, 1, L, 4, .6); flow(g, p1, f, put - 30, L, 3, .025, 8); dot(g, you[0], you[1], 13, L); text(g, 'you', you[0], you[1] - 44, 40, L, 1, 800); const u = io(f, put + 2, cont + 14); if (u > 0) {path(g, fly, 0, u, R, 4, .7); const q = fly[Math.round(u * 40)]; if (u < 1) cookie(g, q[0], q[1], .7, R);}
        const k = pop(f, cont + 12); if (k > 0) {dot(g, far[0], far[1], 13 * k, R); cookie(g, far[0], far[1] + 62, .62 * k, R); for (let i = 0; i < 2; i++) ring(g, far[0], far[1], ((f - cont + i * 20) % 40) / 40, R, 120); path(g, p2, 0, ss(f, cont + 24, cont + 44), R, 6); flow(g, p2, f, cont + 34, R, 4, .03, 10);}
        server(g, site[0], site[1], C, f, .95); text(g, 'The website', site[0], site[1] + 145, 38, K.wh, 1, 800);
      }},
      {from: noPw, at: [715, 420], draw: (g, f) => {
        camera(g, f, [[noPw, 1000, 520, .98], [sees - 6, 930, 560, 1.08, 30], [change - 10, 960, 470, 1.1, 30], [but - 8, 930, 575, 1.12, 30], [np - 10, 960, 470, 1.1, 30], [cure, 1000, 520, .98, 36], [rem - 4, 1000, 525, 1.02, 60]]); mesh(g, f, .6);
        const wave = io(f, cancel, cancel + 46), back = cl((f - again) / 60), nw = ss(f, change + 8, change + 12), acc = f > opens && wave < .9 ? R : C;
        floors(g, f, FLOORS, {ripples: [(f - change - 10) / 40, (f - change - 46) / 40, (f - np - 6) / 40, (f - two - 4) / 40, (f - stop) / 40], lockNew: nw, lockOpen: Math.sin(Math.PI * cl((f - change + 2) / 22)), code: Math.max(ss(f, noCd - 4, noCd + 10) * (1 - ss(f, change - 16, change - 6)), ss(f, two - 4, two + 10)), wave, back, acc, top: Math.max(ss(f, again, again + 12), f > change && f < but ? .6 : 0)});
        const c0 = FLOORS.at(0, 0, 0), cp = FLOORS.at(-345, 90, 1), cx = FLOORS.at(-335, 100, 1), ac = FLOORS.at(-335, 90, 2), ent0: P[] = curve([240, 800], cp), live = wave < .75;
        ([['not asked', noPw + 10, -30], ['not sent', noCd + 10, 60]] as const).forEach(([t, h, y], i) => {const q = FLOORS.at(-370, y, 0), a = pop(f, h) * (1 - ss(f, change - 14, change - 4)); chip(g, t, q[0] - 130, q[1] + (i ? 30 : -40), DIM, a, 34);});
        if (f > sees - 8) {path(g, ent0, 0, ss(f, sees - 6, sees + 14), R, 7, live ? 1 : .35); if (live) flow(g, ent0, f, sees + 6, R, 4, .03, 11); cookie(g, 240, 800, .8, live ? R : DIM, live ? 1 : .5); text(g, 'the copy', 240, 860, 36, live ? R : K.mu, 1, 800); if (live) {path(g, [cx, ac], 0, ss(f, opens - 4, opens + 10), R, 7); flow(g, [cx, ac], f, opens + 4, R, 3, .05, 10);} ring(g, ac[0], ac[1], (f - opens - 8) / 26, R, 160); ring(g, cp[0], cp[1], ((f - but) % 26) / 26, R, f > but && live ? 170 : 1); cross(g, cp[0] - 60, cp[1] + 8, 2, K.wh, ss(f, cancel + 36, cancel + 48));}
        if (f > again) DEV.slice(0, 3).forEach(([x, y], i) => {const a = FLOORS.at(x, y, 1), p = curve(a, [c0[0] - 60 + i * 60, c0[1] + 30], true), t = (f - again - 4 - i * 9) / 16; path(g, p, 0, cl(t), AM, 4, .8 * (1 - ss(f, rem + 20, rem + 34))); comet(g, p, t, AM, 10); comet(g, p, 1 - (t - 1.2), L, 10);});
        ([['Login', AM], ['Open sessions', f > cancel ? L : V], ['Account', C]] as const).forEach(([n, c], k) => lab(g, n, FLOORS.at(372, 130, k), 1400, f, noPw + 4 + k * 5, c, k === (f < sees ? 0 : f < change ? 1 : f < but ? 0 : f < np ? 1 : f < cure ? 0 : 1)));
        void tick; void card;
      }},
    ],
    caps: [
      ['Now someone copies it', copies - 6, put - 8, {2: R}], ['Same record. Another continent.', cont - 8, noPw - 8, {2: R, 3: R}], ['No password. No code.', noPw + 4, sees - 6, {0: R, 2: R}], ['A valid wristband is enough', sees, change - 8, {2: R}],
      ['New password: only this floor', change + 2, but - 6, {0: AM, 1: AM}], ['The copy is already inside', but + 2, np - 8, {3: R, 4: R}], ['Neither one reaches the copy', two - 10, cure - 6, {5: R}], ['Cancel every wristband', cancel - 2, again - 4, {0: L}], ['Then check everyone again', again, rem - 6, {1: AM}], ['Remember: sign out everywhere', rem, 9999, {1: L, 2: L, 3: L}],
    ],
  };
});
