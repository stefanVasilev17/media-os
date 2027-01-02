import { useEffect, useRef } from 'react';

/** Runs `refresh` every `intervalMs` while `active`. A hidden tab waits and catches up when it is shown again. */
export function usePolling(active: boolean, refresh: () => void, intervalMs: number) {
  const latest = useRef(refresh);
  useEffect(() => {latest.current = refresh;});
  useEffect(() => {
    if (!active) return;
    let missed = false;
    const tick = () => {
      if (document.hidden) missed = true;
      else latest.current();
    };
    const catchUp = () => {
      if (document.hidden || !missed) return;
      missed = false;
      latest.current();
    };
    const timer = window.setInterval(tick, intervalMs);
    document.addEventListener('visibilitychange', catchUp);
    return () => {
      window.clearInterval(timer);
      document.removeEventListener('visibilitychange', catchUp);
    };
  }, [active, intervalMs]);
}
