export function validateUniversalGraph(graph:unknown,trustedAsset:(asset:{id:string;blobSha:string})=>boolean):{frames:number};
export function parseUniversalGraph(raw:string,trustedAsset:(asset:{id:string;blobSha:string})=>boolean):{frames:number};
