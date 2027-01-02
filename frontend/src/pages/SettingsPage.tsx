import { useEffect, useState } from 'react';
import { RefreshCw } from 'lucide-react';
import { loadAiControl, updateAiControl, type AiControlState } from '../api/aiControlApi';
import { loadSystemVersionInfo, type SystemVersionInfo } from '../api/systemApi';
import { RetiredMediaPanel } from '../components/RetiredMediaPanel';
import { hardRefreshApplication } from '../lib/cacheRefresh';

function formatDate(value: string | undefined | null) {
  if (!value || value === 'unknown') return 'Unknown';
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : date.toLocaleString();
}

function formatTokens(value: number | undefined | null) {
  if (value == null) return '—';
  return new Intl.NumberFormat().format(value);
}

export function SettingsPage() {
  const [system, setSystem] = useState<SystemVersionInfo | null>(null);
  const [aiControl, setAiControl] = useState<AiControlState | null>(null);
  const [loading, setLoading] = useState(false);
  const [aiBusy, setAiBusy] = useState(false);
  const [refreshingApp, setRefreshingApp] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function refreshVersion() {
    setLoading(true);
    setError(null);
    try {
      setSystem(await loadSystemVersionInfo());
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Could not load system version');
    } finally {
      setLoading(false);
    }
  }

  async function refreshAiControl() {
    setAiBusy(true);
    setError(null);
    try {
      setAiControl(await loadAiControl());
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Could not load AI spending controls');
    } finally {
      setAiBusy(false);
    }
  }

  useEffect(() => {
    void refreshVersion();
    void refreshAiControl();
  }, []);

  async function setPaidAi(enabled: boolean) {
    setAiBusy(true);
    setError(null);
    try {
      setAiControl(await updateAiControl({ paidAiEnabled: enabled }));
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Could not update Paid AI');
    } finally {
      setAiBusy(false);
    }
  }

  async function setAutoRepair(enabled: boolean) {
    setAiBusy(true);
    setError(null);
    try {
      setAiControl(await updateAiControl({ autoRepairEnabled: enabled }));
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Could not update automatic repair');
    } finally {
      setAiBusy(false);
    }
  }

  async function hardRefresh() {
    setRefreshingApp(true);
    setError(null);
    try {
      await hardRefreshApplication();
    } catch (cause) {
      setRefreshingApp(false);
      setError(cause instanceof Error ? cause.message : 'Hard refresh failed');
    }
  }

  return (
    <main className="media-os-page media-os-settings-page">
      <h1>Settings</h1>

      {error && <div className="media-os-inline-error">{error}</div>}

      <section className="media-os-settings-card policy-card">
        <div>
          <h2>{!aiControl ? 'Paid AI' : aiControl.paidAiEnabled ? 'Paid AI is on' : 'Paid AI is off'}</h2>
          <p>{!aiControl ? 'Checking…' : aiControl.paidAiEnabled
            ? 'AI calls that cost money can run.' + (aiControl.autoRepairEnabled ? ' Automatic repair is on and can add more of them.' : '')
            : 'AI calls that cost money are blocked.'}</p>
        </div>
        <button disabled={aiBusy || !aiControl} onClick={() => void setPaidAi(!aiControl?.paidAiEnabled)}>
          {aiBusy ? 'Updating…' : aiControl?.paidAiEnabled ? 'Disable paid AI' : 'Enable paid AI'}
        </button>
      </section>

      {aiControl?.safetyMode==='ENGINEERING_TRIAL' && <p>Only one engineering trial can run. Everything else paid is blocked.</p>}
      {aiControl?.safetyMode==='ENGINEERING_DAILY' && <p>You approve every AI request with its own maximum charge. There is no daily limit.</p>}
      {aiControl?.paidAiEnabled && aiControl.safetyMode!=='ENGINEERING_TRIAL' && aiControl.safetyMode!=='ENGINEERING_DAILY' && (
        <section className="media-os-settings-card policy-card">
          <div>
            <h2>Automatic repair</h2>
            <p>When on, a failed check can trigger one extra paid call.</p>
          </div>
          <button disabled={aiBusy} onClick={() => void setAutoRepair(!aiControl.autoRepairEnabled)}>
            {aiControl.autoRepairEnabled ? 'Disable auto-repair' : 'Allow auto-repair'}
          </button>
        </section>
      )}

      {aiControl && (
        <section className="media-os-settings-card release-card">
          <div className="media-os-card-heading">
            <div>
              <h2>AI use this month</h2>
            </div>
            <button disabled={aiBusy} onClick={() => void refreshAiControl()}>
              <RefreshCw size={16} className={aiBusy ? 'spin' : ''} />
              Refresh
            </button>
          </div>

          <dl className="media-os-settings-grid">
            <div><dt>Tokens</dt><dd>{formatTokens(aiControl.month.totalTokens)}</dd></div>
            <div><dt>Paid calls</dt><dd>{aiControl.month.succeeded}</dd></div>
            <div><dt>Blocked calls</dt><dd>{aiControl.month.blocked}</dd></div>
          </dl>

          {aiControl.recentCalls.length > 0 && (
            <details>
              <summary>Recent AI calls</summary>
              <dl className="media-os-settings-grid">
                {aiControl.recentCalls.slice(0, 6).map(call => (
                  <div key={call.id}>
                    <dt>{call.agentKey} · {call.operation}</dt>
                    <dd>{call.status.toLowerCase()} · {formatTokens(call.totalTokens)} tokens · {formatDate(call.startedAt)}</dd>
                  </div>
                ))}
              </dl>
            </details>
          )}
        </section>
      )}

      <section className="media-os-settings-card release-card">
        <div className="media-os-card-heading">
          <div><h2>Version</h2></div>
          <button disabled={loading} onClick={() => void refreshVersion()}>
            <RefreshCw size={16} className={loading ? 'spin' : ''} />
            Check now
          </button>
        </div>

        <dl className="media-os-settings-grid">
          <div><dt>Running since</dt><dd>{formatDate(system?.startedAt)}</dd></div>
          <div><dt>Commit</dt><dd className="mono">{system?.commitSha?.slice(0, 8) ?? '—'}</dd></div>
          {system?.commitMessage && <div className="wide"><dt>Last change</dt><dd>{system.commitMessage.split('\n')[0]}</dd></div>}
        </dl>
      </section>

      <RetiredMediaPanel />

      <section className="media-os-settings-card policy-card">
        <div>
          <h2>Old screen after an update?</h2>
          <p>Clears this browser's copy of MediaOS and reloads it. Your episodes stay as they are.</p>
        </div>
        <button disabled={refreshingApp} onClick={() => void hardRefresh()}>
          {refreshingApp ? 'Reloading…' : 'Reload MediaOS'}
        </button>
      </section>

      <p className="media-os-settings-more"><a href="#/control">AI Control Center</a></p>
    </main>
  );
}
