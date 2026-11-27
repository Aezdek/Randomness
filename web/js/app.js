import { store } from './store.js';
import { focusView, planView, todayView, topicsView } from './views.js';
import { isoDate, now } from './time.js';
import { draft, todoView } from './todo.js';
import { trackerUi } from './tracker.js';
import { syncUi, syncView } from './syncview.js';
import { forgetToken, saveSyncConfig, startSync, syncNow } from './sync.js';

const VIEWS = { today: todayView, plan: planView, todo: todoView, topics: topicsView, sync: syncView };
const main = document.getElementById('main');
const focus = document.getElementById('focus');

const route = () => (VIEWS[location.hash.slice(1)] ? location.hash.slice(1) : 'today');

function render({ scroll = false } = {}) {
  const r = route();
  const active = document.activeElement;
  const keep = active && active.id && main.contains(active) ? { id: active.id, start: active.selectionStart, end: active.selectionEnd } : null;
  main.innerHTML = VIEWS[r]();
  if (keep) {
    const el = document.getElementById(keep.id);
    if (el) { el.focus({ preventScroll: true }); try { el.setSelectionRange(keep.start, keep.end); } catch {} }
  }
  document.querySelectorAll('[data-nav]').forEach((a) => a.setAttribute('aria-current', a.dataset.nav === r ? 'page' : 'false'));
  if (document.body.classList.contains('focusing')) focus.innerHTML = focusView();
  if (scroll && r === 'plan') {
    document.getElementById(`d-${isoDate(now())}`)?.scrollIntoView({ block: 'start' });
  }
}

document.addEventListener('click', (e) => {
  const toggle = e.target.closest('[data-toggle]');
  if (toggle) {
    store.toggleDone(toggle.dataset.toggle);
    return;
  }
  const todoToggle = e.target.closest('[data-todo-toggle]');
  if (todoToggle) return store.toggleTodo(todoToggle.dataset.todoToggle);
  const todoRemove = e.target.closest('[data-todo-remove]');
  if (todoRemove) return store.removeTodo(todoRemove.dataset.todoRemove);
  if (e.target.closest('[data-todo-clear]')) return store.clearDoneTodos();
  const cs = e.target.closest('[data-cs-concepts],[data-cs-topicals],[data-cs-cp],[data-cs-open],[data-cs-notes]');
  if (cs) {
    const d = cs.dataset;
    if (d.csConcepts) return store.cycleConcepts(d.csConcepts);
    if (d.csTopicals) return store.cycleTopicals(d.csTopicals);
    if (d.csCp) return store.toggleCheckpoint(d.csCp);
    if (d.csOpen) {
      const n = Number(d.csOpen);
      trackerUi.open.has(n) ? trackerUi.open.delete(n) : trackerUi.open.add(n);
      return render();
    }
    if (d.csNotes) {
      const opening = !trackerUi.editing.has(d.csNotes);
      opening ? trackerUi.editing.add(d.csNotes) : trackerUi.editing.delete(d.csNotes);
      render();
      if (opening) document.getElementById(`n-${d.csNotes}`)?.focus();
      return;
    }
  }
  if (e.target.closest('[data-sync-now]')) return runSync();
  if (e.target.closest('[data-sync-forget]')) {
    forgetToken();
    syncUi.message = 'Token removed. Sync is off.';
    return render();
  }
  const topic = e.target.closest('[data-topic]');
  if (topic) {
    const [subject, name] = topic.dataset.topic.split('|');
    store.cycleTopic(subject, name);
    return;
  }
  if (e.target.closest('[data-focus]')) {
    document.body.classList.add('focusing');
    focus.innerHTML = focusView();
    focus.hidden = false;
    focus.querySelector('button')?.focus();
    return;
  }
  if (e.target.closest('[data-unfocus]')) leaveFocus();
});

async function runSync() {
  syncUi.busy = true;
  render();
  const result = await syncNow();
  syncUi.busy = false;
  syncUi.message = { ok: 'Synced.', 'not-configured': 'Add a sync token first.', unauthorized: 'The server rejected the sync token.' }[result]
    || store.syncStatus().lastError || 'Will retry.';
  render();
}

document.addEventListener('submit', (e) => {
  if (e.target.closest('[data-sync-form]')) {
    e.preventDefault();
    saveSyncConfig(e.target.server.value, e.target.token.value);
    syncUi.message = 'Saved.';
    runSync();
    return;
  }
  const form = e.target.closest('[data-todo-form]');
  if (!form) return;
  e.preventDefault();
  const text = form.text.value.trim();
  if (!text) return;
  draft.text = '';
  store.addTodo(text, form.subject.value);
  document.getElementById('todo-text')?.focus();
});

document.addEventListener('input', (e) => {
  if (e.target.dataset.notesFor) store.setNotes(e.target.dataset.notesFor, e.target.value);
  if (e.target.id === 'todo-text') draft.text = e.target.value;
  if (e.target.name === 'subject') draft.subject = e.target.value;
});

function leaveFocus() {
  document.body.classList.remove('focusing');
  focus.hidden = true;
}

document.addEventListener('keydown', (e) => {
  if (e.key === 'Escape' && document.body.classList.contains('focusing')) leaveFocus();
});

store.subscribe(() => render());
window.addEventListener('hashchange', () => {
  render({ scroll: true });
  window.scrollTo({ top: route() === 'plan' ? window.scrollY : 0 });
});

setInterval(() => {
  if (route() === 'today') render();
  else if (document.body.classList.contains('focusing')) focus.innerHTML = focusView();
}, 30000);

render({ scroll: true });

startSync();

if ('serviceWorker' in navigator && location.protocol !== 'file:') {
  navigator.serviceWorker.register('sw.js').catch(() => {});
}
