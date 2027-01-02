import {camera, chip, cl, comet, cookie, cross, curve, flow, G, glass, io, K, lock, mesh, mix, P, path, pop, rgba, ring, rr, ss, text, tick} from './kit';
import {scene} from './Stage';
const R = K.red, L = K.lime, C = K.cy, V = K.vi, N = ['Video', 'Email', 'Bank', 'Shop'], X = (i: number) => 350 + i * 400;
/** A tool of the kit: a red hexagon with its number. */
function tool(g: G, x: number, y: number, s: number, n: string, rot: number) {g.save(); g.translate(x, y); g.scale(s, s); g.beginPath(); for (let i = 0; i < 6; i++) {const a = i * Math.PI / 3 + rot; g[i ? 'lineTo' : 'moveTo'](46 * Math.cos(a), 46 * Math.sin(a));} g.closePath(); g.fillStyle = '#2A0F2C'; g.fill(); g.strokeStyle = R; g.lineWidth = 6; g.stroke(); text(g, n, 0, 2, 46, K.wh, 1, 800); g.restore();}

/** SHOT06. One tall building: the rule upstairs, the cabinet downstairs. */
export const Shot06GeneratedScene = scene('SHOT06', ({say}) => {
  const foot = say('The attacker has a foothold'), rest = say('not in the rest of the phone'), flaw = say('adds a second flaw'), over = say('hand over files'), outs = say('files from outside the room'), most = say('And now comes'), rule = say('Remember the rule');
  const argue = say('does not argue with that rule'), under = say('go underneath it'), file = say('straight to the file'), stores = say('where Safari stores'), ins = say('Inside the browser'), drawer = say('its own locked drawer'), below = say('Seen from below'), cab = say('in the same cabinet'), never = say('The rule was never broken'), diff = say('on a different floor');
  return {
    enter: [700, 475],
    views: [{from: 0, draw: (g, f) => {
      camera(g, f, [[0, 350, 330, 1.9], [20, 960, 585, .85, 44], [flaw - 10, 560, 480, 1.25, 34], [over, 800, 600, .95, 34], [most, 960, 585, .85, 34], [rule - 4, 960, 360, 1.05, 34], [under - 2, 860, 560, 1, 18], [under + 18, 1000, 790, 1.12, 26], [ins - 8, 960, 350, 1.08, 30], [below - 6, 1060, 800, 1.16, 30], [never - 8, 960, 585, .85, 36]]);
      mesh(g, f, .5); const dn = ss(f, under + 10, file + 10), hole = Math.max(.35 * ss(f, outs, outs + 14), ss(f, under - 4, under + 12)), wide = ss(f, never, never + 20);
      // Downstairs; it steps back while the story is upstairs, so nothing sits under the caption
      const up = Math.max(ss(f, flaw - 10, flaw + 16) * (1 - ss(f, over - 6, over + 14)), ss(f, rule - 4, rule + 24) * (1 - ss(f, under - 2, under + 16)), ss(f, ins - 8, ins + 14) * (1 - ss(f, below - 6, below + 16))), seen0 = 1 - .9 * up;
      g.globalAlpha = (.45 + .55 * dn) * seen0; glass(g, 60, 640, 1800, 430, 40, dn > .5 ? R : '#56659B', 1, .55); text(g, 'the rest of the phone', 580, 682, 36, dn > .5 ? K.wh : K.mu, 1, 800, 'left'); g.globalAlpha = seen0;
      glass(g, 560, 720, 1260, 310, 36, dn > .6 ? R : '#56659B', 1, .92); const open = ss(f, file, file + 16); text(g, 'Safari cookie file', 1190, 772, 50, K.wh, ss(f, file + 7, file + 18), 800); N.forEach((n, i) => {const x = 730 + i * 305, seen = f > cab - 26 + i * 9 && f < 1e9; cookie(g, x, 872, .88 * mix(.6, 1, pop(f, stores - 6 + i * 5)), seen ? R : L, open); text(g, n, x, 950, 38, K.mu, open); if (f > cab - 26) ring(g, x, 872, (f - cab + 26 - i * 9) / 24, R, 190);});
      if (open < 1) {const sh = f > rest ? 7 * Math.sin((f - rest) * .9) * (1 - ss(f, rest, rest + 26)) : 0; g.globalAlpha = (1 - ss(f, file, file + 7)) * seen0; lock(g, 1190 + sh, 870, 2.2, '#8C9AC8');} g.globalAlpha = 1; ring(g, 1190, 870, (f - rest) / 26, C, 260);
      // Floor
      g.fillStyle = '#131C4A'; g.fillRect(-200, 556, 2320, 38); g.fillStyle = C; g.fillRect(-200, 554, 2320, 4); if (hole > 0) {g.fillStyle = '#05071A'; g.fillRect(350 - 52 * hole, 550, 104 * hole, 48); g.strokeStyle = R; g.lineWidth = 4; g.strokeRect(350 - 52 * hole, 548, 104 * hole, 52);}
      // Upstairs
      text(g, 'inside Safari', 100, 108, 36, K.mu, 1, 800, 'left'); const rl = ss(f, rule, rule + 24); if (rl > 0) {path(g, [[470, 108], [1820, 108]], 0, rl, wide > .5 ? L : C, 5); text(g, '', 0, 0, 1, C);}
      N.forEach((n, i) => {const x = X(i), hot = i ? Math.max(0, 1 - Math.abs(f - drawer - i * 9) / 14, f > rule && f < argue ? .5 + .5 * Math.sin(f * .2 - i) : 0) : 0; glass(g, x - 170, 160, 340, 340, 30, i ? wide > .5 ? L : C : R, 1, .88); text(g, n, x, 218, 50, K.wh, 1, 800); if (i) {lock(g, x, 358, 1.55 + .2 * hot, wide > .5 ? L : C); g.fillStyle = rgba(C, .12 * hot); rr(g, x - 170, 160, 340, 340, 30); g.fill(); ring(g, x, 360, (f - drawer - i * 9) / 24, C, 200);}});
      const two = pop(f, flaw + 4); g.save(); glass(g, 250, 268, 200, 92, 24, R, 1, .95); text(g, '</>', 350, 316, 52, K.wh, 1, 800); g.restore(); tool(g, mix(350, 295, Math.min(1, two)), 430, 1, '1', f * .01); if (two > 0) tool(g, 405 + (1 - Math.min(1, two)) * 300, 430 - (1 - Math.min(1, two)) * 200, two, '2', -f * .012); ring(g, 350, 380, (f - foot) / 26, R, 260); ring(g, 405, 430, (f - flaw - 10) / 24, R, 200); path(g, [[300, 395], [400, 395]], 0, 0, R, 4);
      // The kit asks upstairs, then goes down
      [argue, argue + 22, argue + 42].forEach((h, k) => {const a: P = [470, 320 + k * 40], b: P = [578, 350]; comet(g, [a, b], cl((f - h) / 10), R, 13); ring(g, 578, 350, (f - h - 10) / 20, C, 150); const u = (f - h - 10) / 14; if (u > 0 && u < 1) comet(g, curve(b, [500, 450]), u, R, 8 * (1 - u) + 2);}); cross(g, 750, 455, 1.2, R, ss(f, argue + 12, argue + 24) * (1 - ss(f, ins - 20, ins - 10)));
      const d: P[] = [[350, 480], [350, 870], [550, 870]], ghost = ss(f, over, over + 30) * (1 - ss(f, most, most + 16)); if (ghost > 0) {g.globalAlpha = ghost; g.setLineDash([18, 16]); g.lineDashOffset = -f * 1.5; g.strokeStyle = R; g.lineWidth = 6; g.beginPath(); g.moveTo(350, 480); g.lineTo(350, 870); g.lineTo(550, 870); g.stroke(); g.setLineDash([]); g.globalAlpha = 1; chip(g, 'files, please', 350, 740, R, pop(f, outs), 36);}
      const go = io(f, under, file + 6); path(g, d, 0, go, R, 8); comet(g, d, go, R, 17); flow(g, d, f, file + 4, R, 4, .03, 11); ring(g, 556, 870, (f - file - 4) / 26, R, 240);
      if (wide > 0) {chip(g, 'the rule holds', 1420, 108, L, pop(f, never + 8), 40); chip(g, 'a different floor', 350, 965, R, pop(f, diff), 40); tick(g, 1640, 108, 0, L, 0);}
      void V;
    }}],
    caps: [
      ['Only the first wall', 54, foot - 6, {2: R, 3: R}], ['Inside Safari, not the phone', foot + 2, flaw - 8, {1: L}], ['A second flaw joins', flaw, over - 6, {1: R, 2: R}], ['Ask the system for files', over + 2, most - 6, {4: R}], ['Remember the rule', rule, argue - 8, {2: C}], ['Upstairs, every lock holds', argue, under - 6, {3: C, 2: C}],
      ['So it goes underneath', under, file - 2, {3: R}], ['Straight to the cookie file', file + 4, ins - 8, {3: R, 4: R}], ['Upstairs: locked drawers', ins, below - 8, {0: C}], ['Downstairs: one cabinet', below, never - 8, {0: R}], ['The rule was never broken', never, diff - 6, {3: L, 4: L}], ['It was on a different floor', diff - 2, 9999, {4: R, 5: R}],
    ],
  };
});
