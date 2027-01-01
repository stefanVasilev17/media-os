import * as T from 'three';
import {random} from 'remotion';
import {canvas} from './shot01Kit';
import {mat, world} from './shot04Kit';
/** Story moments: the plug meets the old socket, the socket changes, the scan line brings the table. */
export const HIT = 84, SWAP = 168, JOINED = 240, WIPE = 288, WIPED = 318, REFUSED = 840;
export type World = {scene: T.Scene; cam: (f: number) => number[]; update: (f: number) => void};
export const room = (r: T.WebGLRenderer) => {const w = world(r, '#0d151c', 90, 210), {s, box, sun, hemi, lamp, put} = w; sun.intensity = 2; sun.position.set(-26, 46, 38); hemi.intensity = .95; s.environmentIntensity = .45; lamp('#ffd2a0', 620, -40, 28, 18, 80); lamp('#8fc9e2', 480, 42, 28, 20, 80); box(280, 100, 1, mat('#1a252e', 0, .95), 0, 44, -36); return {...w, put};};
export const desk = (w: ReturnType<typeof room>) => {const wood = canvas(1024, 1024, g => {g.fillStyle = '#4a3323'; g.fillRect(0, 0, 1024, 1024); for (let k = 0; k < 1400; k++) {g.fillStyle = `rgba(${random('w' + k) > .5 ? '110,76,50' : '28,18,10'},.12)`; g.fillRect(0, random('y' + k) * 1024, 1024, 1 + random('h' + k) * 4);}}); w.put(new T.Mesh(new T.BoxGeometry(190, 2, 80), new T.MeshStandardMaterial({map: wood, roughness: .85})), 0, -1, 0);};
