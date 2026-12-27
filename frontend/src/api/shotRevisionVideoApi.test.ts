import { afterEach, describe, expect, it, vi } from 'vitest';
import { shotRevisionVideoApi } from './shotRevisionVideoApi';

const episodeId = 'd347eca3-24a1-47e1-9919-ff67ec61d2f0';
const shot = 'SHOT 01';
const path = `/api/v1/episodes/${episodeId}/shot-revisions/SHOT%2001/render-video`;
const run = { renderId: 'render', shotRevision: 3, scriptRevision: 1, visualPlanRevision: 2, status: 'QUEUED', progress: 0 };
afterEach(() => vi.unstubAllGlobals());

describe('revision video API', () => {
  it('binds universal render consent to the exact selected graph version', async () => {
    vi.stubGlobal('window', {location:{origin:'https://media-os.test'}});
    const version='95be130f-2ac0-4b6d-83e4-4266fe770a65';
    const fetcher=vi.fn().mockResolvedValueOnce(Response.json({token:'fresh',header:'X-XSRF-TOKEN'}))
      .mockResolvedValueOnce(Response.json({...run,universalVersionId:version}));
    vi.stubGlobal('fetch',fetcher);
    await shotRevisionVideoApi.render(episodeId,shot,3,'Review exact graph',undefined,undefined,version);
    expect(JSON.parse(fetcher.mock.calls[1][1].body).universalVersionId).toBe(version);
  });
  it('gets uncached render history and preserves the backend range URL', async () => {
    const completed = { ...run, status: 'SUCCEEDED', videoUrl: '/api/v1/remotion/renders/render/video' };
    const history = { enabled: true, runs: [completed, { ...run, shotRevision: 2 }] };
    const fetcher = vi.fn().mockResolvedValue(Response.json(history));
    vi.stubGlobal('fetch', fetcher);
    await expect(shotRevisionVideoApi.history(episodeId, shot)).resolves.toEqual(history);
    expect(fetcher).toHaveBeenCalledWith(path, expect.objectContaining({ cache: 'no-store' }));
  });

  it('sends one exact Director decision with fresh CSRF and does not retry a rejected render', async () => {
    vi.stubGlobal('window', { location: { origin: 'https://media-os.test' } });
    const fetcher = vi.fn()
      .mockResolvedValueOnce(Response.json({ token: 'fresh', header: 'X-XSRF-TOKEN' }))
      .mockResolvedValueOnce(Response.json({ detail: 'Revision changed' }, { status: 409 }));
    vi.stubGlobal('fetch', fetcher);
    await expect(shotRevisionVideoApi.render(episodeId, shot, 3, 'Review the sequence')).rejects.toThrow('Revision changed');
    expect(fetcher).toHaveBeenCalledTimes(2);
    expect(fetcher.mock.calls[0][0]).toBe('/api/v1/auth/csrf');
    const [url, options] = fetcher.mock.calls[1];
    expect(url).toBe(path);
    expect(options.method).toBe('POST');
    expect(options.headers.get('X-XSRF-TOKEN')).toBe('fresh');
    expect(JSON.parse(options.body)).toEqual({
      shotRevision: 3, decision: 'DIRECTOR_APPROVE_VIDEO_RENDER', directorNote: 'Review the sequence',
    });
  });
});
