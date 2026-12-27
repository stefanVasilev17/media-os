export const fields:readonly string[];
export function hasPackageGraph(p:unknown):boolean;
export function decodePackageV8Render(p:unknown):{plan:unknown;graph:unknown};
export function verifyPackageV8Render(p:unknown,digest:(value:string)=>string):{plan:unknown;graph:unknown};
