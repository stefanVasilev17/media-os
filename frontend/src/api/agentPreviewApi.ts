import type { CreativeStageKey } from './creativeApi';
import type { DirectorMode } from './directorApi';

export type AgentActionPreview = {
  zeroTokenPreview: boolean;
  agentKey: string;
  agentName: string;
  operation: string;
  model: string;
  plannedPaidCalls: number;
  maxOutputTokens: number;
  maxChargeMicros?: number | null;
  paidAiEnabled: boolean;
  apiConfigured: boolean;
  autoRepairEnabled: boolean;
  canRun: boolean;
  blockers: string[];
  previewMutatesState: boolean;
  previewUsesPaidAi: boolean;
  contextSources: string[];
  onSuccess: string[];
  locksAutomatically: boolean;
  authorizationToken?: string | null;
  authorizationExpiresAt?: string | null;
  authorizationSingleUse?: boolean;
  messageCharacters?: number;
  currentRevision?: number;
  hasArtifact?: boolean;
  upstreamReady?: boolean;
  action?: string;
  mode?: string;
};

const previewAuthorizations = new Map<string, string>();
const previewCaps = new Map<string, number>();

function rememberAuthorization(preview: AgentActionPreview) {
  previewAuthorizations.delete(preview.operation);
  previewCaps.delete(preview.operation);
  if (preview.canRun && preview.authorizationToken) {
    previewAuthorizations.set(preview.operation, preview.authorizationToken);
    if(preview.maxChargeMicros != null) previewCaps.set(preview.operation, preview.maxChargeMicros);
  }
  return preview;
}

export function takePreviewAuthorization(operation: string) {
  const key = operation.toUpperCase();
  const token = previewAuthorizations.get(key) || '';
  previewAuthorizations.delete(key);
  previewCaps.delete(key);
  return token;
}

export function takePreviewAuthorizationHeaders(operation: string): Record<string,string> {
  const cap=previewCaps.get(operation.toUpperCase());
  const token=takePreviewAuthorization(operation);
  if(cap == null) return {'X-MediaOS-Preview-Authorization':token};
  if(!Number.isSafeInteger(cap) || cap<=0 || !window.confirm('Authorize one AI call at maximum USD '+(cap/1000000).toFixed(6)+'?')) throw new Error('AI cost consent cancelled. Refresh preview.');
  return {'X-MediaOS-Preview-Authorization':token,'X-MediaOS-AI-Max-Charge-Micros':String(cap)};
}

async function readError(response: Response) {
  const text = await response.text();
  if (!text) return `Request failed with HTTP ${response.status}.`;
  try {
    const parsed = JSON.parse(text) as { detail?: string; message?: string; error?: string };
    return parsed.detail || parsed.message || parsed.error || text;
  } catch {
    return text;
  }
}

async function request<T>(url: string, init?: RequestInit): Promise<T> {
  const response = await fetch(url, { cache: 'no-store', ...init });
  if (!response.ok) throw new Error(await readError(response));
  return response.json();
}

export async function previewDirectorAction(message: string, mode: DirectorMode = 'DISCUSS') {
  return rememberAuthorization(await request<AgentActionPreview>('/api/v1/previews/director', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ message, mode })
  }));
}

export async function previewCreativeAction(stageKey: CreativeStageKey, action: 'GENERATE' | 'REVISE', message = '') {
  return rememberAuthorization(await request<AgentActionPreview>(`/api/v1/previews/creative/${stageKey.toLowerCase()}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ action, message })
  }));
}

export async function previewTopicGeneration() {
  return rememberAuthorization(await request<AgentActionPreview>('/api/v1/previews/topics'));
}
