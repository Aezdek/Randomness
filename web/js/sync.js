import { store } from './store.js';

// Pushes queued edits and pulls everyone else's. Runs shortly after each edit, when the tab
// regains focus or the network comes back, and every minute while open. Offline? Edits stay
// queued in localStorage and go up on the next successful run.
const CFG = 'lockin.sync';

export function syncConfig() {
  let c = {};
  try { c = JSON.parse(localStorage.getItem(CFG)) || {}; } catch {}
  const sameOrigin = location.protocol === 'https:' || location.hostname === 'localhost' || location.hostname === '127.0.0.1';
  return { server: c.server || (sameOrigin ? location.origin : 'https://study.aezdek.xyz'), token: c.token || '' };
}

export function saveSyncConfig(server, token) {
  const current = syncConfig();
  const next = { server: server.trim().replace(/\/+$/, '') || current.server, token: token.trim() || current.token };
  try { localStorage.setItem(CFG, JSON.stringify(next)); } catch {}
}

export function forgetToken() {
  const { server } = syncConfig();
  try { localStorage.setItem(CFG, JSON.stringify({ server, token: '' })); } catch {}
}

let running = null;
let again = false;
let timer = null;

export function syncSoon(delay = 1500) {
  clearTimeout(timer);
  timer = setTimeout(syncNow, delay);
}

export async function syncNow() {
  if (running) { again = true; return running; }
  running = (async () => {
    const { server, token } = syncConfig();
    if (!token) return 'not-configured';
    try {
      let more = true;
      while (more) {
        const req = store.snapshot();
        const res = await fetch(`${server}/api/sync`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
          body: JSON.stringify(req),
          cache: 'no-store',
          redirect: 'error',
        });
        if (res.status === 401 || res.status === 403) { store.failed('The server rejected the sync token.'); return 'unauthorized'; }
        if (!res.ok) { store.failed(`Server error ${res.status}.`); return 'retry'; }
        const body = await res.json();
        store.merge(req.changes, body);
        more = Boolean(body.more);
      }
      return 'ok';
    } catch {
      store.failed('Offline. Changes are saved here and will sync later.');
      return 'retry';
    }
  })();
  try { return await running; } finally {
    running = null;
    if (again) { again = false; syncSoon(500); }
  }
}

export function startSync() {
  store.onLocalChange = () => syncSoon();
  window.addEventListener('online', () => syncSoon(200));
  document.addEventListener('visibilitychange', () => { if (document.visibilityState === 'visible') syncSoon(200); });
  setInterval(() => { if (document.visibilityState === 'visible') syncNow(); }, 60000);
  syncSoon(0);
}
