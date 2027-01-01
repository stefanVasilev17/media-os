import * as T from 'three';
import {slab} from './shot01Kit';
import {mat} from './shot04Kit';
import {face, Row} from './shot09Kit';
/** Story moments: laptops -> front door -> laptops -> two roles of RSA. */
export const HOUSE = 757, THIEF = 940, SPLIT = 1182, CRACK = 826, RECOVER = 1004, EXPOSE = 1084, FAKE = 1292, RSA_BROWN = '#5d4a33';
export type World = {scene: T.Scene; cam: (f: number) => number[]; update: (f: number, c: T.PerspectiveCamera) => void};
export const paper = (w: number, h: number, rows: Row[]) => {const g = new T.Group(), b = new T.Mesh(slab(w, h, .12, .2, .02, mat('#d8d2c4', 0, .9)).geometry, mat('#d8d2c4', 0, .9)); g.add(b); const p = face(w - .3, h - .3, rows, '#d8d2c4'); p.position.z = .13; g.add(p); return g;};
