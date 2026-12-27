import { directorMutation } from '../auth/localSession';

export type RevisionVideoRun = {
  renderId: string;
  shotRevision: number;
  scriptRevision: number;
  visualPlanRevision: number;
  status: 'QUEUED' | 'RUNNING' | 'SUCCEEDED' | 'FAILED';
  progress: number;
  error?: string;
  videoUrl?: string;
  artifactSha256?: string;
  videoLocked?: boolean;
  universalVersionId?: string;
};

export type RevisionVideoHistory = { enabled: boolean; runs: RevisionVideoRun[]; universalVersionId?: string; universalRenderReady?: boolean };

const path = (episodeId: string, shotKey: string) =>
  `/api/v1/episodes/${encodeURIComponent(episodeId)}/shot-revisions/${encodeURIComponent(shotKey)}/render-video`;

async function read<T>(response: Response): Promise<T> {
  if (!response.ok) {
    const text = await response.text();
    let detail = text;
    try {
      const data = JSON.parse(text) as { detail?: string; message?: string; error?: string } | null;
      detail = data?.detail || data?.message || data?.error || text;
    } catch { /* plain-text error */ }
    throw new Error(`MediaOS HTTP ${response.status}${detail ? ': ' + detail : ''}`);
  }
  return response.json() as Promise<T>;
}

export const shotRevisionVideoApi = {
  lock: async (episodeId: string, shotKey: string, run: RevisionVideoRun, directorNote: string) =>
    read(await directorMutation(path(episodeId, shotKey).replace(/render-video$/, 'video-lock'), {
      method: 'POST', headers: {'Content-Type':'application/json'},
      body: JSON.stringify({renderId:run.renderId,shotRevision:run.shotRevision,artifactSha256:run.artifactSha256,decision:'DIRECTOR_LOCK_VIDEO',directorNote}),
    })),
  history: async (episodeId: string, shotKey: string, signal?: AbortSignal) =>
    read<RevisionVideoHistory>(await fetch(path(episodeId, shotKey), { cache: 'no-store', signal })),
  render: async (episodeId: string, shotKey: string, shotRevision: number, directorNote: string, signal?: AbortSignal, retryOf?: string, universalVersionId?: string) =>
    read<RevisionVideoRun>(await directorMutation(path(episodeId, shotKey), {
      method: 'POST', cache: 'no-store', signal,
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ shotRevision, decision: 'DIRECTOR_APPROVE_VIDEO_RENDER', directorNote, retryOf, universalVersionId }),
    })),
};
