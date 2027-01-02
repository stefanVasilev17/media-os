import { useEffect, useState } from 'react';
import { directorMutation } from '../auth/localSession';
import { counted, episodeTotals, megabytes, type RetiredInventory } from '../lib/retiredMedia';

const url = '/api/v1/episode-packages/retired-media';

async function checked(response: Response): Promise<RetiredInventory> {
  const body = await response.json().catch(() => null);
  if (!response.ok) throw new Error(body?.message ?? body?.detail ?? 'The request failed (' + response.status + ').');
  return body as RetiredInventory;
}

/** The exact stored files of the episodes the Director removed, and one confirmed way to delete them for good. */
export function RetiredMediaPanel() {
  const [list, setList] = useState<RetiredInventory | null>(null);
  const [agreed, setAgreed] = useState(false);
  const [busy, setBusy] = useState(false);
  const [deleted, setDeleted] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    fetch(url, { cache: 'no-store' }).then(checked).then(setList).catch(cause => setError((cause as Error).message));
  }, []);

  async function remove() {
    if (!list || busy) return;
    setBusy(true); setError(''); setAgreed(false);
    try {
      setList(await checked(await directorMutation(url + '/delete', {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ confirmPermanentDelete: true, digest: list.digest }),
      })));
      setDeleted(true);
    } catch (cause) {
      setError((cause as Error).message);
      await fetch(url, { cache: 'no-store' }).then(checked).then(setList).catch(() => setList(null));
    } finally { setBusy(false); }
  }

  if (!error && !deleted && !list?.files) return null;
  return <section className="media-os-settings-card release-card">
    <div className="media-os-card-heading"><div><h2>Files of removed episodes</h2></div></div>
    {error && <p role="alert">{error}</p>}
    {deleted && !list?.files && <p role="status">All files are deleted.</p>}
    {!!list?.files && <>
      <p>{counted(list.files, 'file')}, {megabytes(list.bytes)}. They are not used by any other episode.</p>
      <dl className="media-os-settings-grid">
        {episodeTotals(list.items).map(total => <div key={total.episodeKey}>
          <dt>{total.episodeKey}</dt>
          <dd>{counted(total.videos, 'video')}, {counted(total.voices, 'voice')}, {megabytes(total.bytes)}{total.locked > 0 && ', ' + total.locked + ' locked'}</dd>
        </div>)}
      </dl>
      <details>
        <summary>Show every file</summary>
        <ul>{list.items.map((item, index) => <li key={index}>
          {item.episodeKey} {item.shot} · {item.kind === 'VIDEO' ? 'video' : 'voice'} · {megabytes(item.bytes)} · {item.createdAt.slice(0, 10)}{item.locked && ' · locked'}
        </li>)}</ul>
      </details>
      <label><input type="checkbox" checked={agreed} disabled={busy} onChange={event => setAgreed(event.target.checked)} />{' '}
        Delete {counted(list.files, 'file')} for good. This cannot be undone.</label>
      <p><button type="button" className="media-os-hard-refresh" disabled={!agreed || busy} onClick={() => void remove()}>{busy ? 'Deleting…' : 'Delete files'}</button></p>
    </>}
  </section>;
}
