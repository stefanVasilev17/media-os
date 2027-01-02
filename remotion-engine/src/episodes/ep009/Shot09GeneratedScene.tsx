import {AM, camera, chip, cl, code, comet, cross, curve, flow, G, glass, hex, io, K, lock, mesh, mini, mix, P, path, phone, plate, pop, rgba, ring, rr, ss, text, tick} from './kit';
import {scene} from './Stage';
const R = K.red, L = K.lime, C = K.cy, V = K.vi;
function cursor(g: G, x: number, y: number, c: string, a = 1) {if (a <= 0) return; g.save(); g.globalAlpha *= cl(a); g.fillStyle = c; g.beginPath(); g.moveTo(x, y); g.lineTo(x + 34, y + 14); g.lineTo(x + 17, y + 19); g.lineTo(x + 11, y + 36); g.closePath(); g.fill(); g.restore();}
/** The repaired line, used by every view of this SHOT. */
function line(g: G, x: number, y: number, w: number, t: string, c: string, a = 1, s = 46) {if (a <= 0) return; g.save(); g.globalAlpha *= cl(a); rr(g, x - w / 2, y - s * .95, w, s * 1.9, 18); g.fillStyle = '#0E1638'; g.fill(); g.fillStyle = rgba(c, .2); g.fill(); g.strokeStyle = c; g.lineWidth = 4; g.stroke(); text(g, t, x, y, s, c, 1, 800); g.restore();}

/** SHOT09. One repaired line, two readers. */
export const Shot09GeneratedScene = scene('SHOT09', ({say}) => {
  const why = say('Why would anyone'), open = say('WebKit is open source'), many = say('Many people can study'), tst = say('test it,'), imp = say('improve it'), rep = say('when engineers repair'), add = say('they often add a test'), good = say('That is good engineering');
  const other = say('But read the test'), dir = say('in the other direction'), broke = say('it tells you what'), never = say('it never comes back'), saw = say('Researchers saw the attackers'), run = say('run them on visitors'), hid = say('inside a hidden frame'), q1 = say('A test like that'), upd = say('Has this phone been updated yet'), no = say('The researchers saw no sign');
  const less = say('But the lesson remains'), two = say('two readers'), one = say('One uses it'), shut = say('close the door'), oth = say('The other uses it'), where = say('where the door is');
  const Q = Array.from({length: 8}, (_, i) => ({i, x: 1010 + i % 4 * 240, y: 265 + (i >> 2) * 390, old: i === 2 || i === 5}));
  return {
    enter: [1260, 740],
    views: [
      {from: 0, draw: (g, f) => {
        camera(g, f, [[0, 960, 500, 1.1], [open - 10, 960, 495, 1, 40], [rep - 6, 1030, 500, 1.1, 40], [good, 1050, 500, 1.13, 60]]); mesh(g, f, .6); const t = pop(f, rep + 10), ad = pop(f, add), ok = ss(f, good - 2, good + 8);
        code(g, 960, 450, 940, 720, C, {seed: 21, rows: 11, title: 'WebKit, open source', grow: ss(f, 8, 50)}); if (t > 0) {rr(g, 505, 420, 910, 74, 14); g.fillStyle = '#0C1236'; g.fill(); line(g, 960, 457, 900 * Math.min(1, t), '+  check the edge', L, 1, 42); ring(g, 960, 457, (f - rep - 12) / 26, L, 420);}
        for (let i = 0; i < 9; i++) {const h = open + 4 + i * 6, k = pop(f, h), a = f * .018 + i * 1.9, x = 960 + (360 + 90 * Math.sin(i * 3)) * Math.cos(a * .6 + i), y = 440 + (250 + 30 * Math.cos(i * 5)) * Math.sin(a * .8 + i * 2), c = [C, V, AM, L][i % 4], rest = ss(f, rep - 10, rep + 10), side = i % 2 ? 1 : -1; cursor(g, mix(x, 960 + side * (560 + i * 14), rest), mix(y, 200 + i * 62, rest), c, k); if (k > 0 && rest < .5 && i % 3 === 0) {rr(g, x - 120, y + 42, 190, 8, 4); g.fillStyle = rgba(c, .5); g.fill();}}
        ([['study', many, 250], ['test', tst, 450], ['improve', imp, 650]] as const).forEach(([n, h, y], i) => chip(g, n, 250, y, [C, AM, L][i], pop(f, h) * (1 - ss(f, rep - 10, rep)), 46)); ring(g, 960, 450, (f - why - 20) / 30, C, 520);
        if (ad > 0) {const c = ok > .5 ? L : AM; path(g, [[1420, 457], [1530, 457]], 0, ss(f, add, add + 10), c, 6); g.save(); g.translate(1640, 457); g.scale(ad, ad); g.beginPath(); g.arc(0, 0, 104, 0, 7); g.fillStyle = '#0E1638'; g.fill(); g.strokeStyle = c; g.lineWidth = 7; g.stroke(); text(g, 'test', 0, -34, 46, K.wh, 1, 800); if (ok > 0) tick(g, 0, 36, 1.7, L, ok); else {g.lineWidth = 7; g.beginPath(); g.arc(0, 38, 22, f * .2, f * .2 + 4.4); g.stroke();} g.restore(); ring(g, 1640, 457, (f - good) / 26, L, 260); for (const h of [never, never + 22, never + 44]) {const u = (f - h) / 14; comet(g, [[1040, 60], [1000, 420]], u, R, 15); ring(g, 1000, 420, u - 1, L, 220); if (u > 1 && u < 2) comet(g, curve([1000, 420], [1330 - (h - never) * 12, 200]), u - 1, R, 11 * (2 - u) + 2);}}
      }},
      {from: other, at: [960, 457], draw: (g, f) => {
        camera(g, f, [[other, 960, 470, 1.08], [broke - 6, 960, 500, 1, 34]]); mesh(g, f, .6); const fl = io(f, dir - 4, dir + 22) * Math.PI, c = Math.cos(fl), back = c < 0, b = ss(f, broke - 4, broke + 18);
        g.save(); g.translate(960, 290); g.scale(1, Math.max(.03, Math.abs(c))); line(g, 0, 0, 1040, back ? 'the edge was NOT checked before' : '+  check the edge', back ? R : L, 1, 58); g.restore(); text(g, back ? 'read backwards' : 'read forwards', 960, 150, 42, back ? R : L, Math.abs(c), 800); ring(g, 960, 290, (f - dir - 12) / 26, R, 560);
        if (b > 0) {g.globalAlpha = b; g.beginPath(); g.moveTo(760, 350); g.lineTo(1160, 350); g.lineTo(1040, 660); g.lineTo(880, 660); g.closePath(); const q = g.createLinearGradient(0, 350, 0, 660); q.addColorStop(0, rgba(R, .35)); q.addColorStop(1, rgba(R, .05)); g.fillStyle = q; g.fill(); g.save(); g.translate(960, 690); plate(g, 1120, 330, C, 1, 40); hex(g, 1120, 330, C, f, [[0, 0, broke + 16, R], [0, 0, broke + 40, R]], [0, 0, 95 * b]); g.restore(); g.globalAlpha = 1; text(g, 'the old hole', 960, 690, 44, K.wh, ss(f, broke + 10, broke + 22), 800);}
      }},
      {from: saw, draw: (g, f) => {
        camera(g, f, [[saw, 560, 505, 1.02], [run - 6, 960, 495, 1, 40]]); mesh(g, f, .6); const bl = ss(f, no, no + 20), k = 1 + .1 * Math.sin(f * .3), fr: P = [330, 700]; phone(g, 330, 480, .92, f, C);
        const h = pop(f, saw + 20); g.strokeStyle = R; g.lineWidth = 6; if (h > 0) {const z = 27 * k * h; g.fillStyle = '#1A0B24'; g.fillRect(fr[0] - z, fr[1] - z, 2 * z, 2 * z); g.strokeRect(fr[0] - z, fr[1] - z, 2 * z, 2 * z); text(g, '?', fr[0], fr[1] + 2, 38, R, h, 800); ring(g, fr[0], fr[1], (f % 36) / 36, R, 120);} chip(g, 'hidden frame', 640, 850, R, pop(f, hid), 40); if (f > hid) path(g, [[520, 835], [372, 730]], 0, ss(f, hid, hid + 10), R, 4);
        ([['public test', 620, 200], ['public test', 620, 300], ['public test', 620, 400]] as const).forEach(([t, x, y], i) => {const u = io(f, saw + 20 + i * 12, saw + 54 + i * 12), a = pop(f, saw + 4 + i * 8); if (u < 1) chip(g, t, mix(x, fr[0], u), mix(y, fr[1], u), AM, a * (1 - .7 * u), 34);});
        Q.forEach(({i, x, y, old}) => {const t0 = run + 4 + i * 5, p = curve([365, 700], [x - 75, y + 20]), ans = f > upd + i * 4, c = ans && bl < .5 ? old ? R : L : C; path(g, p, 0, ss(f, t0, t0 + 18), R, 3, .5 * (1 - .6 * bl)); comet(g, p, cl((f - t0) / 18), R, 10); if (f > q1 && bl < 1) comet(g, p, ((f - q1) * .025 + i * .13) % 1, R, 8); mini(g, x, y, 290, c, Math.min(1, pop(f, run - 10 + i * 3))); if (ans) {text(g, bl > .5 ? '?' : old ? 'No' : 'Yes', x, y + 34, bl > .5 ? 82 : 62, bl > .5 ? K.mu : K.wh, 1, 800); ring(g, x, y, (f - upd - i * 4) / 20, old ? R : L, 190);}});
        chip(g, 'no sign that these tests worked', 1370, 460, L, pop(f, no + 6), 42);
      }},
      {from: less, draw: (g, f) => {
        camera(g, f, [[less, 960, 480, 1.18], [two - 6, 960, 490, 1, 36], [shut - 20, 930, 490, 1.03, 30], [oth, 985, 490, 1.03, 34], [where + 12, 960, 490, 1, 50]]); mesh(g, f, .6); code(g, 960, 470, 660, 620, C, {seed: 21, rows: 9}); line(g, 960, 470, 630, '+  check the edge', L, 1, 44);
        const a = curve([620, 470], [440, 470]), b = curve([1300, 470], [1480, 470]); path(g, a, 0, ss(f, two, two + 16), L, 7); path(g, b, 0, ss(f, two + 6, two + 22), R, 7); flow(g, a, f, two + 12, L, 3, .04); flow(g, b, f, two + 18, R, 3, .04); const cs = ss(f, shut - 4, shut + 8), fd = ss(f, where - 10, where + 4);
        mini(g, 290, 470, 520, cs > .5 ? L : C, Math.min(1, pop(f, two + 6))); if (f > two + 10) lock(g, 290, 490, 2.5, L, 1 - cs); ring(g, 290, 470, (f - shut) / 26, L, 330); text(g, 'closes the door', 290, 800, 48, L, ss(f, shut, shut + 10), 800);
        mini(g, 1630, 470, 520, fd > .5 ? R : C, Math.min(1, pop(f, two + 12))); const sx = fd < 1 ? mix(1630 + 90 * Math.sin(f * .09), 1620, fd) : 1620, sy = fd < 1 ? mix(470 + 160 * Math.sin(f * .061), 455, fd) : 455; if (f > oth) {g.strokeStyle = R; g.lineWidth = 10; g.beginPath(); g.arc(sx, sy, 62, 0, 7); g.fillStyle = rgba(R, .14); g.fill(); g.stroke(); path(g, [[sx + 46, sy + 46], [sx + 100, sy + 104]], 0, 1, R, 11); if (fd >= 1) {text(g, '!', sx, sy + 3, 76, K.wh, 1, 800); ring(g, sx, sy, ((f - where) % 34) / 34, R, 190);}} text(g, 'finds the door', 1630, 800, 48, R, ss(f, where, where + 10), 800); void glass; void cross;
      }},
    ],
    caps: [
      ['Why make the repair public?', 54, open - 8, {4: L}], ['Open source: everyone can read it', open, rep - 8, {0: C, 1: C}], ['One bug is repaired', rep + 4, add - 6, {3: L}], ['And gets a test', add, good - 4, {3: AM}], ['Good engineering', good, other - 8, {0: L}], ['Now read it backwards', other, broke - 6, {3: R}], ['It shows what was broken', broke, saw - 8, {4: R}],
      ['Attackers reused public tests', saw + 6, hid - 8, {0: R}], ['Inside a hidden frame', hid, upd - 8, {2: R, 3: R}], ['Updated yet?', upd, no - 6, {0: L, 1: L}], ['No sign that they worked', no + 4, less - 8, {0: L, 1: L}], ['One repair, two readers', two - 14, one - 4, {2: AM, 3: AM}], ['One closes the door', one, oth - 6, {1: L}], ['The other looks for it', oth, 9999, {2: R}],
    ],
  };
});
