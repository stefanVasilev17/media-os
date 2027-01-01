import * as T from 'three';
import {canvas} from './shot01Kit';
import {F} from './shot04Kit';
/** Story moments where the lens passes through a screen: cafe -> road -> bank desk -> road. */
export const OPEN = 54, DESK = 492, BACK = 762, LOST = 558, REFUSE = 694;
export const OK = '#6fd3a4', BAD = '#ee8570', TXT = '#e8f2f6', SOFT = '#cfe3ec', AMB = '#f0b95c', NAVY = '#0b2233', GLASS = '#101c26';
export type Row = [string, string, number, number];
export const metal = (c: string, r = .6) => new T.MeshStandardMaterial({color: c, roughness: r, metalness: .4});
/** A lit screen: rows of [text, colour, size, y] on a w x h panel, 100 pixels per unit. */
export const face = (w: number, h: number, rows: Row[], bg = NAVY, art?: (g: CanvasRenderingContext2D) => void, px = 100) => {const W = Math.round(w * px), H = Math.round(h * px); return new T.Mesh(new T.PlaneGeometry(w, h), new T.MeshBasicMaterial({map: canvas(W, H, g => {g.fillStyle = bg; g.beginPath(); g.roundRect(4, 4, W - 8, H - 8, Math.min(W, H) * .07); g.fill(); art?.(g); g.textAlign = 'center'; g.textBaseline = 'middle'; rows.forEach(([t, c, z, y]) => {g.font = `800 ${z}px ${F}`; g.fillStyle = c; g.fillText(t, W / 2, y);});}), transparent: true}));};
/** Show the screen whose start time has passed; a fresh one is bright for a moment. */
export const swap = (list: [number, T.Mesh<T.PlaneGeometry, T.MeshBasicMaterial>][], f: number) => list.forEach(([a, m], i) => {m.visible = f >= a && f < (list[i + 1]?.[0] ?? 9999); m.material.color.setScalar(.95 + (a ? .5 * Math.exp(-(f - a) / 7) : 0));});
export const glowTo = (m: T.MeshStandardMaterial, c: string, k: number) => {m.color.set('#54656f').lerp(new T.Color(c), k); m.emissive.copy(m.color); m.emissiveIntensity = .3 + k * .7;};
