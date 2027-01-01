export type Platform = 'YOUTUBE_SHORT' | 'DEV_ARTICLE';
export type Payload = {title: string; description: string; body: string; tags: string[]; sha256: string | null; synthetic: boolean};
export type PostState = 'SCHEDULED' | 'SENDING' | 'UPLOADED' | 'PUBLISHED' | 'CHECK' | 'FAILED';
export type Post = {id: string; packageId: string; episodeKey: string; platform: Platform; sourceId: string; payload: Payload;
  videoUrl: string | null; publishAt: string; state: PostState; url: string | null; issue: string | null; movable: boolean};
export type Ready = {platform: Platform; packageId: string; episodeKey: string; sourceId: string; revision: number; payload: Payload;
  videoUrl: string | null; aiNoteMissing: boolean; problem: string | null; fixView: string | null};
export type CalendarView = {paused: boolean; youtube: {configured: boolean; channel: string | null; issue: string | null};
  devConfigured: boolean; posts: Post[]; ready: Ready[]};

export const platformName: Record<Platform, string> = {YOUTUBE_SHORT: 'YouTube Short', DEV_ARTICLE: 'DEV article'};

export const needsDirector = (post: Pick<Post, 'state'>) => post.state === 'CHECK' || post.state === 'FAILED';

/** What the Director needs to know about a post, in one line. */
export function postStatus(post: Pick<Post, 'state' | 'issue'>, paused: boolean): string {
  switch (post.state) {
    case 'SCHEDULED': return post.issue ?? (paused ? 'Waiting. Publishing is paused.' : 'Will go out at this time.');
    case 'SENDING': return 'Sending now.';
    case 'UPLOADED': return 'On YouTube as private. It opens at this time.';
    case 'PUBLISHED': return 'Published.';
    default: return post.issue ?? 'Needs your decision.';
  }
}

const two = (n: number) => String(n).padStart(2, '0');
export const dayKey = (d: Date) => d.getFullYear() + '-' + two(d.getMonth() + 1) + '-' + two(d.getDate());
/** The value a datetime-local input expects, in the Director's own time zone. */
export const inputTime = (d: Date) => dayKey(d) + 'T' + two(d.getHours()) + ':' + two(d.getMinutes());
export const clock = (iso: string) => {const d = new Date(iso); return two(d.getHours()) + ':' + two(d.getMinutes());};

/** Full weeks from Monday that cover the month. */
export function monthDays(year: number, month: number): Date[] {
  const first = new Date(year, month, 1), lead = (first.getDay() + 6) % 7;
  const count = Math.ceil((lead + new Date(year, month + 1, 0).getDate()) / 7) * 7;
  return Array.from({length: count}, (_, i) => new Date(year, month, 1 - lead + i));
}

/** A calm rhythm: Shorts on Tuesday, Thursday and Saturday evening, one article each Wednesday. Skips days already taken. */
export function suggestTime(platform: Platform, posts: Pick<Post, 'platform' | 'publishAt' | 'state'>[], now = new Date()): Date {
  const days = platform === 'YOUTUBE_SHORT' ? [2, 4, 6] : [3], hour = platform === 'YOUTUBE_SHORT' ? 18 : 15;
  const taken = new Set(posts.filter(p => p.platform === platform && p.state !== 'FAILED').map(p => dayKey(new Date(p.publishAt))));
  for (let i = 1; i < 365; i++) {
    const day = new Date(now.getFullYear(), now.getMonth(), now.getDate() + i, hour);
    if (days.includes(day.getDay()) && !taken.has(dayKey(day))) return day;
  }
  return new Date(now.getFullYear(), now.getMonth(), now.getDate() + 1, hour);
}

export const splitTags = (value: string) => value.split(/[\s,]+/).map(t => t.replace(/^#/, '')).filter(Boolean);
