import type {AssetV4Props} from './src/cinematic-v4/Asset';
type Range={start:number;end:number};
export type LegacyScenePlan={version:1;background:string;accent:string;assets:(Range&{id:AssetV4Props['id'];x:number;y:number;scale:number;rotation:[number,number,number];state:NonNullable<AssetV4Props['state']>})[];links:(Range&{from:number;to:number;color:string;label:string})[];labels:(Range&{text:string;x:number;y:number;width:number;size:number;color:string})[]};
export type ArchitectureScenePlan={version:2;background:string;accent:string;layout:'hero'|'balanced';heading:string;flowStyle:'packets'|'pulse';modules:{title:string;detail:string}[]};
export type PremiumArchitectureScenePlan=Omit<ArchitectureScenePlan,'version'>&{version:3};
export type ScenePlan=LegacyScenePlan|ArchitectureScenePlan|PremiumArchitectureScenePlan;
export function syntheticPremiumArchitecturePlan():PremiumArchitectureScenePlan;
export function syntheticArchitecturePlan():ArchitectureScenePlan;
export const PLAN_PREFIX:string;export const PLAN_SUFFIX:string;export function validatePlan(p:unknown):ScenePlan;export function parsePlanSource(source:string):ScenePlan;export function syntheticPlan():LegacyScenePlan;
