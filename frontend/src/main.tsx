import React from 'react';
import ReactDOM from 'react-dom/client';
import { App } from './App';
import { LocalAuthGate } from './auth/LocalAuthGate';
import '@fontsource-variable/manrope/index.css';
import './styles/global.css';
import './styles/mediaOsProduct.css';
import './styles/mediaOsActivity.css';
import './styles/theme.css';

// A tab opened before a deploy asks for page files that no longer exist: load the new version once.
window.addEventListener('vite:preloadError', event => {
  const key = 'mediaos-reload-after-deploy';
  const last = Number(sessionStorage.getItem(key) || 0);
  if (Date.now() - last < 60_000) return;
  sessionStorage.setItem(key, String(Date.now()));
  event.preventDefault();
  window.location.reload();
});

ReactDOM.createRoot(document.getElementById('root')!).render(
  <React.StrictMode>
    <LocalAuthGate><App /></LocalAuthGate>
  </React.StrictMode>
);
