/** Where each SHOT stands, derived only from saved voice approvals and LOCKs. */
export type ShotStage = 'VOICE' | 'VIDEO' | 'LOCKED';
export type ShotVoice = {shotKey: string; approvedCurrentRevision: boolean; measuredDurationSeconds: number | null};
export type ShotProgress = {shotKey: string; title: string; stage: ShotStage; seconds: number | null};

export function shotProgress(
  shots: readonly {shotKey: string; title: string}[],
  lockedKeys: readonly string[],
  voices: readonly ShotVoice[],
): ShotProgress[] {
  const locked = new Set(lockedKeys);
  return shots.map(shot => {
    const voice = voices.find(item => item.shotKey === shot.shotKey);
    return {
      shotKey: shot.shotKey, title: shot.title,
      stage: locked.has(shot.shotKey) ? 'LOCKED' : voice?.approvedCurrentRevision ? 'VIDEO' : 'VOICE',
      seconds: voice?.measuredDurationSeconds ?? null,
    };
  });
}

/** The first SHOT that still needs the Director, in film order. */
export function nextShot<T extends {stage: ShotStage}>(shots: readonly T[]): T | undefined {
  return shots.find(shot => shot.stage !== 'LOCKED');
}

/** SHOT keys are always SHOT01..SHOTnn, so a count is enough on the episode list. */
export function nextShotKey(shotCount: number, lockedKeys: readonly string[]): string | null {
  const locked = new Set(lockedKeys);
  for (let index = 1; index <= shotCount; index++) {
    const key = 'SHOT' + String(index).padStart(2, '0');
    if (!locked.has(key)) return key;
  }
  return null;
}

export function clock(seconds: number): string {
  const total = Math.round(seconds);
  return Math.floor(total / 60) + ':' + String(total % 60).padStart(2, '0');
}

export function wordCount(text: string): number {
  return text.trim() ? text.trim().split(/\s+/).length : 0;
}
