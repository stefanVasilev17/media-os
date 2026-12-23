import type {AssetV4Props} from './src/cinematic-v4/Asset';
type Range={start:number;end:number};
export type ScenePlan={version:1;background:string;accent:string;assets:(Range&{id:AssetV4Props['id'];x:number;y:number;scale:number;rotation:[number,number,number];state:NonNullable<AssetV4Props['state']>})[];links:(Range&{from:number;to:number;color:string;label:string})[];labels:(Range&{text:string;x:number;y:number;width:number;size:number;color:string})[]};
export const PLAN_PREFIX:string;export const PLAN_SUFFIX:string;export function validatePlan(p:unknown):ScenePlan;export function parsePlanSource(source:string):ScenePlan;export function syntheticPlan():ScenePlan;
