import { store } from './store.js';
import { syncConfig } from './sync.js';

const esc = (s) => String(s).replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));

export const syncUi = { message: '', busy: false };

function ago(ms) {
  const mins = Math.max(0, Math.floor((Date.now() - ms) / 60000));
  if (mins < 1) return 'just now';
  if (mins < 60) return `${mins} min ago`;
  if (mins < 1440) return `${Math.floor(mins / 60)} h ago`;
  return `${Math.floor(mins / 1440)} days ago`;
}

export function syncFooter() {
  const s = store.syncStatus();
  const text = s.lastError && s.pending ? `${s.pending} change${s.pending === 1 ? '' : 's'} saved here, waiting to sync`
    : s.lastSyncAt ? `Synced ${ago(s.lastSyncAt)}` : 'Not synced yet';
  return `<p class="sync-foot"><span>${text}</span><a class="link-btn" href="#sync">Sync settings</a></p>`;
}

export function syncView() {
  const s = store.syncStatus();
  const cfg = syncConfig();
  const row = (label, value) => `<li class="row row--kv"><p class="row-task">${label}</p><p class="row-meta">${esc(value)}</p></li>`;
  return `<header class="head">
      <p class="head-date">Sync</p>
      <p class="head-sub">Everything is saved in this browser first. It goes to your server whenever there's a connection.</p>
    </header>
    <section class="group"><h2>Status</h2>
      <ul class="list">
        ${row('Last synced', s.lastSyncAt ? new Date(s.lastSyncAt).toLocaleString('en-GB', { dateStyle: 'medium', timeStyle: 'short' }) : 'Never')}
        ${row('Waiting to send', s.pending ? `${s.pending} change${s.pending === 1 ? '' : 's'}` : 'Nothing')}
        ${s.lastError ? row('Last attempt', s.lastError) : ''}
        ${row('This device', s.deviceId)}
      </ul>
      <div class="now-actions"><button class="btn btn--ink" data-sync-now ${syncUi.busy || !cfg.token ? 'disabled' : ''}>${syncUi.busy ? 'Syncing…' : 'Sync now'}</button></div>
      ${syncUi.message ? `<p class="hint sync-msg" role="status">${esc(syncUi.message)}</p>` : ''}
    </section>
    <section class="group"><h2>Server</h2>
      <form data-sync-form autocomplete="off">
        <label class="field-label" for="sync-server">Server address</label>
        <input id="sync-server" name="server" class="field" inputmode="url" value="${esc(cfg.server)}">
        <label class="field-label" for="sync-token">${cfg.token ? 'Sync token (saved; type a new one to replace it)' : 'Sync token'}</label>
        <input id="sync-token" name="token" class="field" type="password" autocomplete="off">
        <p class="hint">The token is the LOCKIN_TOKEN set on the server. It's kept in this browser's storage.</p>
        <div class="now-actions"><button class="btn" type="submit">Save</button>${cfg.token ? '<button class="btn btn--ghost" type="button" data-sync-forget>Forget token</button>' : ''}</div>
      </form>
    </section>
    <a class="link-btn" href="#today">Back</a>`;
}
