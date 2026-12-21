import type { WorkspaceContext } from './episodeWorkspaceApi';

export type EpisodeBrief = {
  episodeId: string;
  brief: string;
  sources: string;
  revision: number;
  updatedAt: string;
};

export type EpisodeCreation = {
  id: string;
  episodeNumber: string;
  title: string;
  currentStage: string;
  status: string;
};

export type AgentPreview = {
  canRun: boolean;
  blockers: string[];
  authorizationToken: string | null;
  expiresAt?: string | null;
  authorizationExpiresAt?: string | null;
  model: string;
  zeroTokenPreview: boolean;
  maxChargeMicros?: number | null;
  firstPassMandatoryRules?: number;
  mandatoryRules?: number;
};

async function request<T>(url: string, method = 'GET', data?: object, preview?: string, cap?: number | null): Promise<T> {
  const result = await fetch(url, {
    method,
    cache: 'no-store',
    headers: {
      ...(data === undefined ? {} : { 'Content-Type': 'application/json' }),
      ...(preview ? { 'X-MediaOS-Preview-Authorization': preview } : {}),
      ...(cap != null ? { 'X-MediaOS-AI-Max-Charge-Micros': String(cap) } : {})
    },
    ...(data === undefined ? {} : { body: JSON.stringify(data) })
  });
  if (!result.ok) {
    const raw = await result.text();
    let reason = raw;
    try {
      const parsed = JSON.parse(raw) as { detail?: string; message?: string };
      reason = parsed.detail || parsed.message || raw;
    } catch { /* plain error */ }
    throw new Error('HTTP ' + result.status + ': ' + reason);
  }
  return result.json() as Promise<T>;
}

async function streamResearch(url: string, revision: number, token: string, cap: number,
                              progress: (status: string) => void): Promise<unknown> {
  const response = await fetch(url, {
    method: 'POST', cache: 'no-store',
    headers: {'Content-Type':'application/json','Accept':'text/event-stream','X-MediaOS-Stream':'progress',
      'X-MediaOS-Preview-Authorization':token,'X-MediaOS-AI-Max-Charge-Micros':String(cap)},
    body: JSON.stringify({expectedRevision:revision})
  });
  if (!response.ok) throw new Error('HTTP '+response.status+': Research was not confirmed. Refresh preview.');
  if (!response.headers.get('Content-Type')?.startsWith('text/event-stream') || !response.body)
    throw new Error('Research stream unavailable. Refresh before retrying.');
  const reader=response.body.getReader(), decoder=new TextDecoder('utf-8',{fatal:true});
  let pending='', received=0, result: unknown, terminal=false;
  try {
    for (;;) {
      const chunk=await reader.read();
      if(chunk.done) break;
      received+=chunk.value.byteLength;
      if(received>16*1024*1024) throw new Error('Research response too large.');
      pending+=decoder.decode(chunk.value,{stream:true});
      let boundary;
      while((boundary=pending.indexOf('\n\n'))>=0) {
        const frame=pending.slice(0,boundary); pending=pending.slice(boundary+2);
        const match=/^event: (progress|result|error)\ndata: (.+)$/.exec(frame);
        if(!match || terminal) throw new Error('Research stream invalid.');
        const body=JSON.parse(match[2]);
        if(match[1]==='error') throw new Error('Research did not return a confirmed result. Refresh before retrying.');
        if(match[1]==='progress' && ['RECEIVING','VALIDATING'].includes(body.status)) progress(body.status);
        if(match[1]==='result') {terminal=true;result=body;}
      }
    }
    if(!terminal || pending || decoder.decode()) throw new Error('Research stream incomplete. Refresh before retrying.');
    return result;
  } finally { await reader.cancel().catch(()=>{}); reader.releaseLock(); }
}

export const episodePreparationApi = {
  nextNumber: () => request<{ episodeNumber: string }>('/api/v1/episodes/next-number'),
  create: (episodeNumber: string, title: string, brief: string, sources: string) =>
    request<EpisodeCreation>('/api/v1/episodes','POST',{ episodeNumber, title, brief, sources }),
  brief: (id: string) =>
    request<EpisodeBrief>('/api/v1/episodes/' + encodeURIComponent(id) + '/brief'),
  saveBrief: (id: string, brief: string, sources: string, expectedRevision: number) =>
    request<EpisodeBrief>('/api/v1/episodes/' + encodeURIComponent(id) + '/brief',
      'PUT',{ brief, sources, expectedRevision }),
  context: (id: string) =>
    request<WorkspaceContext>('/api/v1/episodes/' + encodeURIComponent(id) + '/context?scope=ALL'),
  preview: (id: string, stage: 'RESEARCH' | 'SCRIPT' | 'SCENE',
            expectedRevision: number, action: 'GENERATE' | 'REVISE' = 'GENERATE',
            message = '') => {
    const base = '/api/v1/episodes/' + encodeURIComponent(id);
    return stage === 'RESEARCH'
      ? request<AgentPreview>(base + '/research/preview','POST',{ expectedRevision })
      : request<AgentPreview>(base + '/agents/' + stage.toLowerCase() + '/preview',
          'POST',{ action,expectedRevision,message });
  },
  generate: (id: string, stage: 'RESEARCH' | 'SCRIPT' | 'SCENE',
             expectedRevision: number, previewToken: string,
             action: 'GENERATE' | 'REVISE' = 'GENERATE', message = '', cap?: number | null, progress?: (status: string) => void) => {
    const base = '/api/v1/episodes/' + encodeURIComponent(id);
    if(cap != null && (!Number.isSafeInteger(cap) || cap<=0 || !window.confirm('Authorize one AI call at maximum USD '+(cap/1000000).toFixed(6)+'?'))) throw new Error('AI cost consent cancelled. Refresh preview.');
    if(stage === 'RESEARCH' && cap != null && progress) return streamResearch(base+'/research/run',expectedRevision,previewToken,cap,progress);
    return stage === 'RESEARCH'
      ? request<unknown>(base + '/research/run','POST',{ expectedRevision },previewToken,cap)
      : request<unknown>(base + '/agents/' + stage.toLowerCase() + '/run','POST',
          { action,expectedRevision,message },previewToken,cap);
  },
  saveResearchBoundaries: (
    id: string, artifact: Record<string, unknown>, summary: string,
    expectedRevision: number, boundaries: string[]
  ) => request<WorkspaceContext>('/api/v1/episodes/' + encodeURIComponent(id)
      + '/stages/research/draft','POST',{
        expectedRevision,
        summary: summary || 'Director clarified the boundaries of the Research Truth Map.',
        artifact: {
          ...artifact,
          outOfScope: boundaries,
          directorRefinement: 'DIRECTOR_REVIEWED_SCOPE_BOUNDARIES'
        }
      }),
  attachResearchSources: (id: string, expectedRevision: number, sources: string) =>
    request<WorkspaceContext>('/api/v1/episodes/' + encodeURIComponent(id)
      + '/research/sources','PUT',{ expectedRevision,sources }),
  importPackageDraft: (id: string, stage: 'SCRIPT' | 'SCENE', packageId: string) =>
    request<WorkspaceContext>('/api/v1/episodes/' + encodeURIComponent(id)
      + '/stages/' + stage.toLowerCase() + '/draft','POST',{
        expectedRevision:0, artifact:{}, summary:'Import immutable Director package for review', packageId
      }),
  importVerbatimScriptDraft: (id: string, expectedRevision: number, artifact: Record<string, unknown>) =>
    request<WorkspaceContext>('/api/v1/episodes/' + encodeURIComponent(id)
      + '/stages/script/draft','POST',{
        artifact,expectedRevision,
        summary: 'EP002 Director Full Script v4.0, eleven verbatim shots; native Script DRAFT for review only. No AI, no native LOCK.'
      }),
  importApprovedVisualPassDraft: (id: string, expectedRevision: number,
                                   artifact: Record<string, unknown>) =>
    request<WorkspaceContext>('/api/v1/episodes/' + encodeURIComponent(id)
      + '/stages/scene/draft','POST',{
        artifact, expectedRevision,
        summary: 'EP002 Director-approved NEW Visual Pass v1.0, source-exact 11 SHOTs and 59 visual beats, imported for native SCENE review without paid AI or automatic native LOCK.'
      }),
  approveStage: (id: string, stage: 'RESEARCH' | 'SCRIPT' | 'SCENE',
                 expectedRevision: number, directorNote: string) =>
    request<WorkspaceContext>('/api/v1/episodes/' + encodeURIComponent(id)
      + '/stages/' + stage.toLowerCase() + '/director-lock','POST',
        { expectedRevision,decision:'DIRECTOR_APPROVE',directorNote })
};
