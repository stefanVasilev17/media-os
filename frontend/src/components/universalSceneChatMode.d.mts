export type UniversalHead={versionId:string;parentVersionId:string|null;sourceRevisionId:string;rootCommit:string;
 graphSha256:string;reviewRunId:string|null;editable:boolean};
export const GRAPH_BUDGET:Readonly<{maxCalls:number;maxMicros:number}>;
export function checkedGraphHead(value:unknown):UniversalHead|null;
export function graphModeCanEdit(scene:{universal?:UniversalHead|null;enabled:boolean}|undefined,locked:boolean):boolean;
export function graphSelectionMatches(head:UniversalHead|null,task:{sceneVersionId?:string}):boolean;
export function previewMatches(preview:{baseCommit:string;maxCalls:number;maxMicros:number;sceneVersionId?:string|null},task:{maxCalls:number;maxMicros:number;sceneVersionId?:string},baseCommit:string):boolean;
export type GraphRenderSelection={versionId:string|null;busy:boolean};
export function graphRenderBlocker(selection:GraphRenderSelection|undefined,history:{universalVersionId?:string;universalRenderReady?:boolean}|undefined):string;
