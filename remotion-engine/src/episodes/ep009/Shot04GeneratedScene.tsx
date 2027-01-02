import {camera, chip, cl, comet, cookie, curve, flat, flow, G, hex, io, K, lab, mesh, mix, mk, NAMES, P, page, path, plate, pop, rgba, ring, rr, server, shell, ss, stack, text, tick} from './kit';
import {scene} from './Stage';
const R = K.red, L = K.lime, C = K.cy, V = K.vi, SITES = ['Video site', 'Email', 'Bank', 'Shop'];
/** A packet that falls from a to b at frame h, hits and dies: the wall answers with a ring. */
function bounce(g: G, a: P, b: P, f: number, h: number, side: P, c = R) {
  comet(g, [a, b], cl((f - h + 16) / 16), c, 11); const u = (f - h) / 18; if (u > 0 && u < 1) comet(g, curve(b, [b[0] + side[0], b[1] + side[1]]), u, c, 9 * (1 - u) + 2); ring(g, b[0], b[1], u, C, 140);
}

/** SHOT04. Two walls: one below the page, one between the websites. */
export const Shot04GeneratedScene = scene('SHOT04', ({say, total}) => {
  const saf = say('Safari is built'), str = say('every page is a stranger'), room = say('runs inside a closed room'), sb = say('called a sandbox'), draw = say('draw, play video'), play = say('play video'), talk = say('talk to servers'), msg = say('open your messages'), fil = say('search through your files');
  const second = say('there is a second rule'), read = say('read the cookies'), vid = say('The video page'), em = say('the cookie of your email'), two = say('two walls protect you'), below = say('The room keeps'), between = say('And the browser keeps'), ord = say('For ordinary code'), hold = say('both walls hold');
  return {
    enter: [820, 470],
    views: [
      {from: 0, draw: (g, f) => {
        camera(g, f, [[0, 960, 500, 1.06], [saf - 6, 1000, 490, 1, 40], [str + 20, 1180, 510, 1.1, 40]]); mesh(g, f); const PX = 1330;
        ([['Video site', 200], ['Email', 470], ['Shop', 740]] as const).forEach(([n, y], i) => {const h = 12 + i * 7, p = curve([440, y], [PX - 195, 470]); server(g, 290, y - 10, C, f, pop(f, h) * .82); text(g, n, 290, y + 112, 34, K.wh, ss(f, h + 8, h + 18)); path(g, p, 0, ss(f, h + 10, h + 34), C, 4, .7);
          for (let k = 0; k < 4; k++) {const t = (f - h - 26 - k * 66 - i * 22) / 54; if (t > 0 && t < 1 && f < str + 24) {const q = p[Math.round(t * 40)]; g.save(); g.translate(q[0], q[1]); g.scale(.17, .17); page(g, f, 1); shell(g, C, 1, 16); g.restore();}}});
        g.save(); g.translate(PX, 470); g.scale(.96, .96); page(g, f); shell(g, C, 1, 6); g.restore(); const q = pop(f, str); if (q > 0) {chip(g, 'stranger', PX + 250, 190, R, q, 54, 'left'); ring(g, PX, 470, (f - str) / 26, R, 330); ([['who made it?', 290], ['what is inside?', 380], ['what will it do?', 470]] as const).forEach(([t, y], i) => chip(g, t, PX + 250, y + 40, V, pop(f, str + 14 + i * 9), 34, 'left'));}
      }},
      {from: say('So the code of a page'), at: [1330, 470], draw: (g, f) => {
        const a0 = say('So the code of a page'), o = io(f, a0, a0 + 34), S = mk(mix(960, 900, o), mix(470, 215, o), mix(1, .9, o), 208 * o, -.5 * o, 1.2 * o); camera(g, f, [[a0, 960, 500, 1], [sb - 6, 1000, 560, 1.12, 34], [draw - 10, 900, 470, 1.04, 34], [msg - 8, 930, 555, 1.07, 30], [second - 20, 980, 520, 1, 20]]); mesh(g, f, .6);
        const hits: [number, number, number, string?][] = [[0, 0, sb + 4, C], [0, 0, sb + 18, C], [-90, -150, msg + 14, R], [-60, -90, msg + 34, R], [90, 120, fil + 12, R], [-40, 200, fil + 28, R], [60, -40, fil + 44, R]]; stack(g, S, {f, open: o, hits});
        if (o > .5) {NAMES.forEach(([n, c], k) => lab(g, n, S.at(206, 345, k), 1420, f, a0 + 20 + k * 6, c, k === (f < sb ? 1 : f < draw ? 2 : f < msg ? 0 : 2) || (k === 3 && f > msg)));
          ([['draw', draw], ['play video', play], ['talk to servers', talk]] as const).forEach(([n, h], i) => {const a = S.at(-206, -40 + i * 110, 0), b: P = [450, 150 + i * 125], p = curve(a, b); path(g, p, 0, ss(f, h - 2, h + 14), C, 5); flow(g, p, f, h + 8, C, 3, .03, 9); text(g, n, 425, b[1], 46, K.wh, ss(f, h + 4, h + 14), 800, 'right'); tick(g, 425 - 300, b[1], 0, L, 0);});
          hits.slice(2).forEach(([x, y, h], i) => bounce(g, S.at(x * .5, y * .6, 0), S.at(x, y, 2), f, h, [i % 2 ? 150 : -150, -120])); chip(g, 'Messages', 420, 650, L, pop(f, msg) * (1 - ss(f, second - 24, second - 14)), 38); chip(g, 'your files', 420, 750, L, pop(f, fil) * (1 - ss(f, second - 24, second - 14)), 38);}
      }},
      {from: second, at: [900, 220], draw: (g, f) => {
        camera(g, f, [[second, 960, 500, 1.05], [vid - 8, 690, 520, 1.3, 36], [two - 20, 960, 500, 1, 18]]); mesh(g, f, .6); rooms(g, f, mk(960, 560, .92, 300, -.3, .98), second, [em + 6, em + 24, em + 42], f > read);
        chip(g, 'my email cookie, please', 470, 250, R, pop(f, vid + 14) * (1 - ss(f, two - 18, two - 8)), 34); ring(g, 0, 0, 0, L);
      }},
      {from: two, draw: (g, f) => {
        camera(g, f, [[two, 1000, 500, 1.06], [two + 6, 1000, 500, 1, 40], [ord, 1000, 505, 1.01, 80]]); mesh(g, f, .6); const S = mk(790, 330, .7, 345, -.3, 1.02), W3 = f >= below && f < between, B3 = f >= between && f < ord;
        S.on(g, 2); plate(g, 1860, 520, L, ss(f, two, two + 14)); ['Messages', 'Photos', 'Mail', 'Notes', 'Passwords'].forEach((n, i) => {const x = -720 + i * 360; glass(g, x, L, n);}); S.on(g, 1); g.globalAlpha = 1; plate(g, 1860, 520, C, 1); const H: [number, number, number, string?][] = W3 || f > ord ? [] : []; for (let k = 0; k < 4; k++) H.push([0, 0, below + k * 22, C]); for (let k = 0; k < 14; k++) H.push([-780 + ((k * 7) % 14) * 120, -150 + (k * 97) % 300, ord + 6 + k * 9, R]); g.save(); g.scale(1.25, 1.25); hex(g, 1470, 405, C, f, H.map(([x, y, h, c]) => [x / 1.25, y / 1.25, h, c])); g.restore(); if (W3) {rr(g, -930, -260, 1860, 520, 46); g.fillStyle = rgba(C, .14 + .08 * Math.sin(f * .25)); g.fill();} flat(g);
        H.slice(4).forEach(([x, y, h], i) => bounce(g, S.at(x * .96, y * .5, 0), S.at(x, y, 1), f, h, [i % 2 ? 90 : -90, -90])); rooms(g, f, S, two - 60, Array.from({length: 7}, (_, i) => ord + 14 + i * 16), false, B3);
        lab(g, 'between websites', S.at(930, -60, -.25), 1495, f, two + 20, B3 || f > ord ? C : K.mu, B3 || f > ord); lab(g, 'below the page', S.at(930, 200, 1), 1495, f, two + 28, W3 || f > ord ? C : K.mu, W3 || f > ord); lab(g, 'your phone', S.at(930, 200, 2), 1495, f, two + 36, L, f > ord); tick(g, 960, 470, 0, L, 0); void total; void cookie;
      }},
    ],
    caps: [
      ['They cannot simply take it', 30, saf - 8, {1: L}], ['Every page is a stranger', str, room - 24, {4: R}], ['So it runs in a closed room', room, sb - 4, {5: C, 6: C}], ['The sandbox', sb, draw - 8, {1: C}], ['It can draw, play and talk', draw, msg - 8, {1: L}], ['It cannot reach your files', msg + 2, second - 12, {1: R}],
      ['One website, one room', second + 4, vid - 8, {3: C}], ['Your neighbour cannot look in', em - 10, two - 8, {2: R}], ['Two walls protect you', two, below - 6, {0: C, 1: C}], ['Wall one: page and phone', below, between - 6, {0: C, 1: C}], ['Wall two: website and website', between, ord - 6, {0: C, 1: C}], ['Ordinary code always bounces back', ord, 9999, {4: L}],
    ],
  };
});
function glass(g: G, x: number, c: string, n: string) {rr(g, x - 155, -170, 310, 340, 30); g.fillStyle = 'rgba(20,28,74,.6)'; g.fill(); g.strokeStyle = rgba(c, .45); g.lineWidth = 3; g.stroke(); text(g, n, 0 + x, 0, 46, K.wh, .9);}
/** Four websites in four glass rooms; red packets from the first room hit the wall of the second. */
function rooms(g: G, f: number, S: ReturnType<typeof mk>, a0: number, hits: number[], locks: boolean, lit = false) {
  const up = -ss(f, a0 + 12, a0 + 44);
  SITES.forEach((n, i) => {const x = -690 + i * 460, a = ss(f, a0 + i * 5, a0 + 14 + i * 5); S.on(g, 0); g.globalAlpha = a; g.save(); g.translate(x, 0); plate(g, 430, 520, i ? C : V, 1, 26); text(g, n, 0, -180, 58, K.wh, 1, 800); cookie(g, 0, 150, 1.15, i ? L : V); for (let k = 0; k < 3; k++) {rr(g, -160, -110 + k * 52, 320 - (k % 2) * 90, 26, 13); g.fillStyle = rgba(i ? C : V, .25); g.fill();} if (locks && i) {const t = .5 + .5 * Math.sin(f * .2 - i); rr(g, -160, 100, 320, 100, 50); g.strokeStyle = rgba(L, .3 + .5 * t); g.lineWidth = 4; g.stroke();} g.restore(); flat(g);});
  SITES.forEach((_, i) => {const q = S.at(-690 + i * 460, -40, 0), p: P[] = [[q[0], q[1] - 330], [q[0], q[1] - 20]]; path(g, p, 0, ss(f, a0 + 30 + i * 5, a0 + 46 + i * 5), i ? C : V, 2, .25); flow(g, p, f + i * 11, a0 + 50, i ? C : V, 2, .017, 7);});
  for (let i = 0; i < 5; i++) {const x = -920 + i * 460, q = [S.at(x, -260, 0), S.at(x, 260, 0), S.at(x, 260, up * .62), S.at(x, -260, up * .62)], hit = i === 1 ? Math.max(0, ...hits.map(h => f > h ? 1 - (f - h) / 20 : 0)) : 0; g.beginPath(); q.forEach((p, j) => g[j ? 'lineTo' : 'moveTo'](p[0], p[1])); g.closePath(); g.fillStyle = rgba(hit ? R : C, .1 + .35 * hit + (lit ? .12 + .06 * Math.sin(f * .25 + i) : 0)); g.fill(); g.strokeStyle = rgba(hit ? R : C, .8); g.lineWidth = 4; g.stroke();}
  hits.forEach((h, i) => {const m: P = S.at(-460, -60 + (i % 3) * 90, up * .25), s = S.at(-690, 60, -.05), t = (f - h + 14) / 14, u = (f - h) / 16; if (t > 0 && t < 1) comet(g, [s, m], t, R, 12); if (u > 0 && u < 1) comet(g, curve(m, S.at(-620, 200, 0)), u, R, 10 * (1 - u) + 2); ring(g, m[0], m[1], u, R, 150);});
}
