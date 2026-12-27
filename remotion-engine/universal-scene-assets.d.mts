export const SEMANTIC_PILL:{readonly id:string;readonly blobSha:string;readonly component:string;readonly status:string;readonly width:number;readonly height:number;readonly labelLimit:number;readonly properties:readonly string[]};
export const PRIMARY_NODE:typeof SEMANTIC_PILL;
export function approvedAsset(a:{id:string;blobSha:string}):boolean;
export const approvedFlatProfiles:Readonly<Record<string,typeof SEMANTIC_PILL>>;
export const EP003_DATABASE:{readonly id:string;readonly blobSha:string};
export const approvedNativeProfiles:Readonly<Record<string,{blobSha:string;ports:readonly (readonly number[])[]}>>;
