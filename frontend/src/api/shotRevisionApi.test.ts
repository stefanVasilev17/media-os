import { afterEach, expect, it, vi } from 'vitest';
import { shotRevisionApi } from './shotRevisionApi';

afterEach(() => vi.unstubAllGlobals());

it('previews without consent, then sends one exact scoped approval with fresh CSRF and does not retry', async () => {
  vi.stubGlobal('window', { location: { origin: 'https://media-os.test' } });
  const preview = { authorizationToken: 'preview-token', maxChargeMicros: 35400, model: 'deepseek-flash' };
  const fetcher = vi.fn()
    .mockResolvedValueOnce(Response.json({ token: 'first', header: 'X-XSRF-TOKEN' }))
    .mockResolvedValueOnce(Response.json(preview))
    .mockResolvedValueOnce(Response.json({ token: 'second', header: 'X-XSRF-TOKEN' }))
    .mockResolvedValueOnce(Response.json({ detail: 'Approval already used' }, { status: 409 }));
  vi.stubGlobal('fetch', fetcher);
  const episode = 'd347eca3-24a1-47e1-9919-ff67ec61d2f0';
  const base = `/api/v1/episodes/${episode}/shot-revisions/SHOT%2001/ai`;
  const message = 'Change the wall to an amber cylinder.';
  const approved = await shotRevisionApi.preview(episode, 'SHOT 01', 1, message);
  const [previewUrl, previewOpts] = fetcher.mock.calls[1];
  expect(previewUrl).toBe(`${base}/preview`);
  expect(previewOpts.headers.has('X-MediaOS-AI-Max-Charge-Micros')).toBe(false);
  expect(previewOpts.headers.get('X-XSRF-TOKEN')).toBe('first');
  await expect(shotRevisionApi.generate(episode, 'SHOT 01', 1, message,
    approved.authorizationToken, approved.maxChargeMicros)).rejects.toThrow('Approval already used');
  const [runUrl, runOpts] = fetcher.mock.calls[3];
  expect(runUrl).toBe(`${base}/run`);
  expect(runOpts.headers.get('X-XSRF-TOKEN')).toBe('second');
  expect(runOpts.headers.get('X-MediaOS-Preview-Authorization')).toBe('preview-token');
  expect(runOpts.headers.get('X-MediaOS-AI-Max-Charge-Micros')).toBe('35400');
  expect(JSON.parse(runOpts.body)).toEqual({ expectedRevision: 1, message, aiEnabled: true });
  expect(fetcher).toHaveBeenCalledTimes(4);
});
