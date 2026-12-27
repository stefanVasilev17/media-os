export const SEMANTIC_PILL:{readonly id:string;readonly blobSha:string;readonly component:string;readonly status:string;readonly width:number;readonly height:number;readonly properties:readonly string[]};
export function approvedAsset(a:{id:string;blobSha:string}):boolean;
export const approvedFlatProfiles:Readonly<Record<string,typeof SEMANTIC_PILL>>;
