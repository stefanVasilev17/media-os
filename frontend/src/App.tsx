import { Suspense, useEffect, useState } from 'react';
import { AppBar } from './components/AppBar';
import { EP003_REVIEWS } from './routes/ep003Reviews';
import { ShotRenderPage } from './routes/lazyPages';
import { normalizeLegacyRoute, resolvePage } from './routes/resolvePage';
import './styles/pages';

function PageLoading() {
  return <main className="media-os-page"><div className="loading">Opening workspace…</div></main>;
}

function useHashRoute() {
  const [hash, setHash] = useState(() => normalizeLegacyRoute(window.location.hash || '#/'));
  useEffect(() => {
    const onHashChange = () => {
      const raw = window.location.hash || '#/';
      const normalized = normalizeLegacyRoute(raw);
      if (normalized !== raw) {
        window.location.replace(window.location.pathname + window.location.search + normalized);
        return;
      }
      setHash(normalized);
    };
    window.addEventListener('hashchange', onHashChange);
    return () => window.removeEventListener('hashchange', onHashChange);
  }, []);
  return hash;
}

export function App() {
  const hash = useHashRoute();

  if (hash.startsWith('#/render/spline-shot/')) {
    return (
      <Suspense fallback={<div style={{ width: '100vw', height: '100vh', background: '#050913' }} />}>
        <ShotRenderPage />
      </Suspense>
    );
  }

  const Review = EP003_REVIEWS[hash];
  return (
    <div className="media-os-product-shell">
      {!Review && <AppBar hash={hash} />}
      <Suspense fallback={<PageLoading />}>
        {Review ? <Review /> : resolvePage(hash)}
      </Suspense>
    </div>
  );
}
