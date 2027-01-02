import {AM, camera, card, chip, cl, code, comet, curve, flat, flow, G, io, K, lab, mesh, mix, mk, NAMES, P, page, path, plate, pop, rgba, ring, rnd, rr, shell, ss, stack, text, tick} from './kit';
import {PHONE} from './Shot01GeneratedScene';
import {scene} from './Stage';
const R = K.red, C = K.cy, V = K.vi, COLS = 9, ROWS = 9, cx = (i: number) => -226 + i * 56, cy = (j: number) => -249 + j * 61;
/** Memory of the engine: 3 x 3 cells belong to the page, the cell right of them does not. */
function memory(g: G, S: ReturnType<typeof mk>, f: number, o: {cells: number; own: number; shelf: number; bad: number; spread?: number}) {
  S.on(g, 1); plate(g, 560, 620, (o.spread ?? 0) > .7 ? R : V);
  for (let i = 0; i < COLS; i++) for (let j = 0; j < ROWS; j++) {
    const own = i > 2 && i < 6 && j > 2 && j < 6, k = own ? (j - 3) * 3 + i - 3 : i === 6 && j === 5 ? 9 : -1, on = k >= 0 && (k < 9 ? k < o.cells : o.bad > 0), d = Math.hypot(i - 6, j - 5), sp = ss((o.spread ?? 0) * 9, d, d + 1.5) * (own ? 0 : 1), t = k >= 0 && k < 9 ? cl(o.cells - k) : 1;
    rr(g, cx(i) - 24, cy(j) - 26, 48, 52, 9); g.fillStyle = on ? k === 9 ? rgba(R, o.bad) : rgba(AM, .9 * t) : sp > .05 ? rgba(R, .2 + .5 * sp) : rgba(V, own ? .22 : .14 + .1 * Math.max(0, Math.sin(i * 3 + j * 5 + f * .12))); g.fill();
    if (!on && o.shelf > 0) text(g, String(Math.floor(rnd(i * 7 + j * 13) * 9)), cx(i), cy(j), 24, K.mu, .55 * o.shelf * (1 - sp), 700); if (on) text(g, k === 9 ? '!' : 'x', cx(i), cy(j), 28, '#0A1030', 1, 800);
  }
  for (let a = 0; a < 3; a++) for (let b = 0; b < 3; b++) {const me = a === 1 && b === 1; rr(g, cx(a * 3) - 32, cy(b * 3) - 35, 176, 192, 15); g.strokeStyle = me ? rgba(AM, o.own) : rgba(K.mu, .4 * o.shelf); g.lineWidth = me ? 5 : 2.5; if (!me || o.own) g.stroke(); if (!me && o.own < 1 && a === 1 && b === 1) g.stroke();}
  flat(g);
}

/** SHOT05. One dive: from the page into the engine, to the one cell that is not its own. */
export const Shot05GeneratedScene = scene('SHOT05', ({say}) => {
  const how = say('So how does'), wk = say('an engine called WebKit'), job = say('Its job is'), see = say('something you can see'), quick = say('To do that quickly'), shelf = say('boxes on a shelf'), size = say('Every box has a size'), chk = say('the engine must check'), edge = say('past the edge');
  const dec = say('In December'), good = say('was not good enough'), wr = say('Code from a page could write'), bey = say('beyond its own box'), into = say('into the memory beside'), oob = say('out of bounds write'), chg = say('Change the right value'), trust = say('starts to trust'), noL = say('The page is no longer'), ctl = say('beginning to take control');
  return {
    enter: [900, 300],
    views: [
      {from: 0, draw: (g, f) => {
        const S = PHONE(1), up = io(f, wk - 30, wk); camera(g, f, [[0, 1000, 520, 1], [wk - 24, 1030, 505, 1.07, 40]]); mesh(g, f, .6); stack(g, S, {f, open: 1, page: 0}); void how;
        const q = mk(900, 215 - 90 * up, .9, 208, -.5, 1.2), a = S.at(-60, -60, 0); q.on(g, 0); g.globalAlpha = 1; page(g, f, 1, 1); shell(g, C, 1, 6); flat(g); const e = S.at(20, 20, 1); const w = S.at(20, 20, 2), lp = curve(a, w, true); if (f > 40 && f < wk - 16) {const u = ((f - 40) % 46) / 46; path(g, lp, 0, 1, C, 3, .3); comet(g, lp, u < .5 ? u * 2 : 2 - u * 2, u < .5 ? C : R, 11); ring(g, w[0], w[1], (u - .5) * 2, R, 170);} for (let i = 0; i < 3; i++) ring(g, e[0], e[1], f > wk - 6 ? ((f - wk + i * 14) % 42) / 42 : 0, V, 260); void a;
        NAMES.forEach(([n, c], k) => lab(g, k === 1 && f > wk - 4 ? 'WebKit' : n, k ? S.at(206, 345, k) : q.at(206, 345, 0), 1420, f, 12 + k * 4, c, k === (f < wk - 20 ? 0 : 1)));
      }},
      {from: job, at: [880, 460], draw: (g, f) => {
        camera(g, f, [[job, 960, 490, 1.06], [see - 10, 1000, 490, 1, 40]]); mesh(g, f, .6); const t = io(f, job + 30, see + 24), b = pop(f, job + 8);
        code(g, 360, 460, 520, 560, C, {seed: 5, rows: 10, grow: ss(f, job - 4, job + 30), title: 'from a stranger', hot: {[Math.floor((f - job) / 8) % 10]: C}}); const a: P[] = [[630, 460], [840, 460]], c: P[] = [[1100, 460], [1345, 460]]; path(g, a, 0, ss(f, job + 12, job + 24), C, 5); flow(g, a, f, job + 18, C, 4, .035, 10); path(g, c, 0, ss(f, job + 30, job + 44), V, 5); flow(g, c, f, job + 38, V, 4, .035, 10);
        g.save(); g.translate(970, 460); g.scale(b, b); g.shadowBlur = 0; rr(g, -130, -130, 260, 260, 40); g.fillStyle = '#141B4E'; g.fill(); g.strokeStyle = V; g.lineWidth = 6; g.stroke(); for (let i = 0; i < 7; i++) for (const [x, y, w, h] of [[-112 + i * 34, -158, 14, 24], [-112 + i * 34, 134, 14, 24], [-158, -112 + i * 34, 24, 14], [134, -112 + i * 34, 24, 14]]) {g.fillStyle = rgba(V, .7); g.fillRect(x, y, w, h);} for (let i = 0; i < 25; i++) {rr(g, -92 + i % 5 * 38, -92 + Math.floor(i / 5) * 38, 30, 30, 6); g.fillStyle = rgba(rnd(i + Math.floor(f / 6)) > .6 ? C : V, .45); g.fill();} rr(g, -105, -34, 210, 68, 16); g.fillStyle = '#0A1030'; g.fill(); text(g, 'WebKit', 0, 2, 50, K.wh, 1, 800); g.restore();
        g.save(); g.translate(1560, 460); g.scale(.92, .92); page(g, f, .2 + .8 * t); shell(g, C, 1, 6); g.restore(); text(g, 'what you see', 1560, 888, 0, C);
      }},
      {from: quick, at: [970, 460], draw: (g, f) => {
        const z = io(f, quick + 6, shelf + 8), S = mk(mix(960, 900, z), mix(430, 128, z), mix(1.15, 2.3, z), mix(0, 118, z), mix(-.5, -.3, z), mix(1.05, .95, z)), zoom = io(f, bey - 10, bey + 20); camera(g, f, [[quick, 960, 490, 1], [dec - 6, 1010, 510, 1.12, 40], [bey - 8, 1120, 560, 1.34, 34], [oob + 30, 1060, 540, 1.16, 60]]); mesh(g, f, .5); void zoom;
        const cells = cl((f - size - 26) / 6, 0, 9), fix = f > good ? f < bey ? .35 + .65 * Math.abs(Math.sin(f * .7)) : .25 : 1, bad = pop(f, bey + 12); memory(g, S, f, {cells, own: ss(f, size - 4, size + 8), shelf: ss(f, shelf - 10, shelf + 10), bad: Math.min(1, bad)});
        const B = S.at(118, 56, 1), I = S.at(54, 56, 1), N = S.at(110, 56, 1), up: P = [B[0] + 60, B[1] - 250]; const guard = pop(f, chk);
        if (guard > 0) {S.on(g, 1); g.strokeStyle = f > bey + 6 ? R : rgba(f > good ? R : C, fix); g.lineWidth = 8; g.beginPath(); g.moveTo(82, -38 - 63 + 0); g.lineTo(82, 90); g.stroke(); flat(g); const p = S.at(82, -110, 1); g.globalAlpha = fix; g.save(); g.translate(p[0] + 10, p[1] - 70); g.scale(guard, guard); g.beginPath(); g.moveTo(0, -62); g.lineTo(52, -42); g.lineTo(52, 8); g.quadraticCurveTo(46, 44, 0, 64); g.quadraticCurveTo(-46, 44, -52, 8); g.lineTo(-52, -42); g.closePath(); g.fillStyle = '#0E1638'; g.fill(); g.strokeStyle = f > good ? R : C; g.lineWidth = 6; g.stroke(); g.restore(); tick(g, p[0] + 10, p[1] - 70, 1.3, f > good ? R : C, 1); g.globalAlpha = 1;}
        for (const h of [edge, edge + 26, edge + 52]) {if (h > dec) continue; const w = S.at(82, 56, 1); comet(g, [I, w], cl((f - h + 10) / 10), AM, 13); ring(g, w[0], w[1], (f - h) / 22, C, 150);} if (f > wr - 4) {comet(g, curve([I[0] - 380, I[1] + 190], I), cl((f - wr) / (bey - wr - 4)), R, 15); comet(g, [I, N], cl((f - bey + 2) / 14), R, 16);} ring(g, N[0], N[1], (f - bey - 12) / 26, R, 260); ring(g, N[0], N[1], (f - into) / 26, R, 200); void up;
        chip(g, 'its own box', I[0] - 360, I[1] - 120, AM, pop(f, size + 6) * (1 - ss(f, oob - 10, oob)), 40); chip(g, 'fixed in December', 480, 540, K.lime, pop(f, dec) * (1 - ss(f, wr - 10, wr)), 40); chip(g, 'not its cell', N[0] + 240, N[1] + 130, R, pop(f, into - 4), 42);
      }},
      {from: chg, at: [1120, 560], draw: (g, f) => {
        camera(g, f, [[chg, 900, 490, 1.08], [trust - 4, 1000, 490, 1, 40], [ctl - 16, 960, 490, 1.05, 50]]); mesh(g, f, .5, f > noL ? '#4A1E48' : K.line); const sw = io(f, trust, trust + 30), red = io(f, noL - 10, ctl + 10), w = 128;
        const t = pop(f, chg + 8), RX = 120 + 3 * 166 + 77, bend = (y0: number, y1: number): P[] => {const o: P[] = [[RX, y0]]; for (let i = 0; i <= 24; i++) {const u = i / 24; o.push([RX + 120 * u * u, mix(mix(y0, y1, .45), y1, 2 * u - u * u)]);} o.push([1210, y1]); return o;};
        const A = bend(385, 270), Z = bend(565, 690), old = 1 - .8 * ss(sw, .1, .6); path(g, A, 0, ss(f, chg + 12, chg + 34), sw > .4 ? '#56659B' : C, 9, old); if (sw < .4) flow(g, A, f, chg + 26, C, 4, .03, 12); path(g, Z, 0, sw, R, 10); if (sw >= 1) flow(g, Z, f, trust + 30, R, 4, .03, 12);
        for (let i = 0; i < 5; i++) {const x = 120 + i * 166, bad = i === 3, mine = i < 3, c = bad ? R : mine ? AM : V; rr(g, x, 398, 154, 154, 24); g.fillStyle = '#0B1030'; g.fill(); g.fillStyle = rgba(c, bad ? .9 : mine ? .8 : .2); g.fill(); g.strokeStyle = c; g.lineWidth = 4; g.stroke(); text(g, mine ? 'x' : bad ? f > chg + 10 ? '!' : '7' : '4', x + 77, 477 - (bad && f > chg + 8 ? 60 * Math.max(0, 1 - t) : 0), 80, mine || bad ? '#0A1030' : K.mu, 1, 800);}
        g.strokeStyle = AM; g.lineWidth = 5; rr(g, 106, 384, 3 * 166 + 16, 182, 30); g.stroke(); text(g, 'its own box', 120, 620, 42, AM, 1, 800, 'left'); text(g, 'the value next door', RX - 30, 330, 42, R, ss(f, chg + 12, chg + 24), 800, 'right'); ring(g, RX, 475, (f - chg - 10) / 24, R, 220); if (f > trust) ring(g, RX, 475, ((f - trust) % 40) / 40, R, 170);
        code(g, 1490, 270, 560, 330, sw > .5 ? '#56659B' : C, {seed: 7, rows: 5, title: 'the engine', a: Math.min(1, pop(f, chg + 16)) * (1 - .5 * sw), hot: sw < .5 ? {[Math.floor((f - chg) / 9) % 5]: C} : {}}); code(g, 1490, 690, 560, 330, R, {seed: 12, rows: 5, title: 'written by the attacker', a: Math.min(1, pop(f, chg + 24)) * (.6 + .4 * sw), hot: sw >= 1 ? {[Math.floor((f - trust) / 9) % 5]: R} : {}}); ring(g, 1215, 690, (f - trust - 28) / 26, R, 240); void card; void curve;
        if (red > 0) {const q = g.createLinearGradient(1900 - 2100 * red, 0, 2200 - 2100 * red, 0); q.addColorStop(0, rgba(R, 0)); q.addColorStop(1, rgba(R, .17)); g.fillStyle = q; g.fillRect(-200, -200, 2400, 1500);} void cl;
      }},
    ],
    caps: [
      ['So how does anyone get out?', 26, wk - 8, {5: R}], ['Meet the engine', wk, job - 6, {2: V}], ['Code from strangers, turned into a page', job + 4, quick - 8, {2: C}], ['Memory: many small boxes', quick + 10, size - 8, {3: V, 2: V}], ['Nothing may pass the edge', chk, dec - 8, {4: C}], ['One check was not good enough', dec + 10, bey - 8, {2: R, 3: R, 4: R, 5: R}],
      ['One cell too far', bey, oob - 8, {2: R, 3: R}], ['Out of bounds write', oob, chg - 8, {0: R, 1: R, 2: R, 3: R}], ['Change the value next door', chg, trust - 8, {2: R}], ['The engine follows the attacker', trust, noL - 8, {4: R}], ['No longer just a page', noL, ctl - 6, {0: R, 1: R}], ['It begins to take control', ctl, 9999, {4: R}],
    ],
  };
});
