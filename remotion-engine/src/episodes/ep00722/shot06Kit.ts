import * as T from 'three';
import {slab, ss} from './shot01Kit';
import {grow, mat, pop, world} from './shot04Kit';
export const DIVE = 48, CAFE = 902, CAP = '#c99a52';
export type Label = [string, string, number, number, number, number, number, number];
/** Labels that face the lens: text, colour, from, to, size, x, y, z. */
export const labels = (text: (t: string, h: number, c: string, x: number, y: number, z: number, p?: T.Object3D) => T.Mesh, p: T.Object3D, l: Label[]) => {const m = l.map(([t, c, , , h]) => text(t, h, c, 0, 0, 0, p)); return (f: number, c: T.Camera) => m.forEach((o, i) => {const [, , a, z, , x, y, q] = l[i]; o.position.set(x, y, q); o.quaternion.copy(c.quaternion); grow(o, f >= a && f < z ? Math.max(.05, pop(f, a)) * (1 - ss(f, z - 6, z)) : 0);});};
export const thiefCard = (w: ReturnType<typeof world>, k: number) => {const g = new T.Group(); w.s.add(g); const c = w.card('#5b2b26', k); g.add(c); const m = w.put(slab(34.6 * k, 7 * k, .8 * k, .5 * k, .04, mat('#0a0f14')), 0, 5.4 * k, .7 * k, g); m.name = 'mask'; [-5.4, 5.4].forEach(x => w.put(new T.Mesh(new T.SphereGeometry(1.7 * k, 20, 14), mat('#dde5e9', .3)), x * k, 5.4 * k, 1.2 * k, g)); return g;};
