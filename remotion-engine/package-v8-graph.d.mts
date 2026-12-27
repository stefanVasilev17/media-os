export type V8BoxPose={visible:boolean;opacity?:number;transform?:string;color?:string;text?:string};
export type V8LinkPose={visible:boolean;color?:string;width?:number;opacity?:number};
export type V8Projection={box:(id:string)=>V8BoxPose;link:(id:string)=>V8LinkPose;point:(id:string,x:number,y:number)=>[number,number];warp:(index:number,x:number,y:number)=>[number,number];path:(index:number,commands:[string,...number[]][],original:string)=>string;cameraTransform?:string;legacyIds:string[]};
export function v8BaseNodes(plan:unknown):{id:string;kind:string;properties:Record<string,unknown>}[];
export function v8Cues(cueFrames:Record<string,number>,frames:number):{id:string;startFrame:number;endFrame:number}[];
export function validatePackageV8Graph(graph:unknown,plan:unknown,cueFrames:Record<string,number>,frames:number):{graph:unknown;cues:ReturnType<typeof v8Cues>};
export function projectPackageV8Frame(graph:unknown,plan:unknown,cueFrames:Record<string,number>,frames:number,frame:number):V8Projection;
export function v8PacketPoint(points:[number,number][],t:number,warp?:(x:number,y:number)=>[number,number]):[number,number];
