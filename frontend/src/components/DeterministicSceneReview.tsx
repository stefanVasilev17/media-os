export type DeterministicScenePlan={
  schemaVersion:string;status:string;blockers:string[];reviewNotes:string[];
  binding:{selectedTakeId:string;motionSourceCommit:string;motionCatalogSha256:string};
  reuse:{requestedKey:string;assetId:string|null;resolution:string}[];
  compositionSha256?:string;
  sceneSpec?:{durationInFrames:number;fps:number;nodes:{key:string;assetId:string}[];
    links:{key:string}[];events:{preset:string;cueId:string;target?:string}[]};
  providerDispatchEnabled:false;productionReleaseAllowed:false;
};

export function DeterministicSceneReview({plan}:{plan:DeterministicScenePlan}){
  return <details>
    <summary><strong>Deterministic Remotion scene · {plan.sceneSpec?'candidate review':'blocked'}</strong></summary>
    <p>{plan.status.replaceAll('_',' ')}. No provider dispatch or production release.</p>
    {plan.blockers.length>0&&<ul>{plan.blockers.map(reason=><li key={reason}>{reason.replaceAll('_',' ')}</li>)}</ul>}
    <p><strong>Reuse:</strong> {plan.reuse.map(r=>r.requestedKey+' → '+(r.assetId??'missing after library search')).join(', ')}</p>
    {plan.sceneSpec&&<>
      <p>{plan.sceneSpec.nodes.length} unique objects · {plan.sceneSpec.links.length} connections · {plan.sceneSpec.events.length} motion events · {plan.sceneSpec.durationInFrames} frames at {plan.sceneSpec.fps} fps.</p>
      <ul>{plan.sceneSpec.events.map((e,i)=><li key={i}>{e.cueId} · {e.preset}{e.target?' → '+e.target:''}</li>)}</ul>
      <p>Composition SHA-256: <code>{plan.compositionSha256}</code></p>
    </>}
    {plan.reviewNotes.length>0&&<ul>{plan.reviewNotes.map(note=><li key={note}>{note.replaceAll('_',' ')}</li>)}</ul>}
    <p>Selected Take: <code>{plan.binding.selectedTakeId}</code> · motion source <code>{plan.binding.motionSourceCommit}</code>.</p>
  </details>;
}
