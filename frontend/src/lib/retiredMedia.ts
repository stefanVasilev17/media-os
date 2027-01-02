export type RetiredItem = {
  episodeKey: string; shot: string; kind: 'VIDEO' | 'VOICE'; bytes: number; createdAt: string; locked: boolean;
};
export type RetiredInventory = { files: number; bytes: number; digest: string; items: RetiredItem[] };
export type EpisodeTotal = { episodeKey: string; videos: number; voices: number; bytes: number; locked: number };

export function episodeTotals(items: RetiredItem[]): EpisodeTotal[] {
  const totals = new Map<string, EpisodeTotal>();
  for (const item of items) {
    const total = totals.get(item.episodeKey) ?? { episodeKey: item.episodeKey, videos: 0, voices: 0, bytes: 0, locked: 0 };
    if (item.kind === 'VIDEO') total.videos++; else total.voices++;
    if (item.locked) total.locked++;
    total.bytes += item.bytes;
    totals.set(item.episodeKey, total);
  }
  return [...totals.values()];
}

export function megabytes(bytes: number): string {
  return (bytes / 1_000_000).toFixed(1) + ' MB';
}

export function counted(amount: number, noun: string): string {
  return amount + ' ' + noun + (amount === 1 ? '' : 's');
}
