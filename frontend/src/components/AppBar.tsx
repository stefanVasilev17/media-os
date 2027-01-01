/** The one bar shared by every MediaOS screen. */
export function AppBar({hash}: {hash: string}) {
  const current = (match: boolean) => match ? 'page' as const : undefined;
  return <header className="app-bar with-session">
    <a className="app-mark" href="#/">MediaOS</a>
    <nav className="app-links" aria-label="MediaOS">
      <a href="#/calendar" aria-current={current(hash.startsWith('#/calendar'))}>Calendar</a>
      <a href="#/episode-packages/import" aria-current={current(hash === '#/episode-packages/import')}>Import</a>
      <a href="#/settings" aria-current={current(hash === '#/settings')}>Settings</a>
    </nav>
  </header>;
}
