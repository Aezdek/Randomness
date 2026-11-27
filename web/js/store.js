import { TOPICS } from './data.js';
import { CS_CHAPTERS } from './cs-data.js';

// Same model as the Android app: every edit writes a new version of one record, stamped with a
// time and this device's id; the highest (updatedAt, origin) wins. Edits wait in `outbox` until
// the server has them, so the app works offline and catches up later.
const KEY = 'lockin.v2';
const OLD_KEY = 'lockin.v1';
const CYCLE = { none: 'shaky', shaky: 'done', done: 'none' };
const CONCEPTS = ['none', 'revising', 'clear'];
const TOPICALS = ['none', 'progress', 'done'];

const TOPIC_DEFAULTS = {};
for (const [subject, list] of Object.entries(TOPICS)) for (const [name, status] of list) TOPIC_DEFAULTS[`${subject}/${name}`] = status;
const CS_DEFAULTS = {};
for (const ch of CS_CHAPTERS) for (const it of ch.items) if (it.concepts) CS_DEFAULTS[it.id] = it.concepts;

const k = (kind, id) => `${kind}:${id}`;
const newId = () => Date.now().toString(36) + Math.random().toString(36).slice(2, 6);

function empty() {
  return { deviceId: 'web-' + Math.random().toString(36).slice(2, 10), entities: {}, outbox: [], cursor: 0, clock: 0, lastSyncAt: null, lastError: null };
}

function load() {
  try {
    const saved = JSON.parse(localStorage.getItem(KEY));
    if (saved && saved.entities) return { ...empty(), ...saved };
  } catch {}
  return migrate(empty());
}

// Carries over a pre-sync (v1) save: ticks, changed topics and to-dos become queued records.
function migrate(doc) {
  let old;
  try { old = JSON.parse(localStorage.getItem(OLD_KEY)); } catch {}
  if (!old) return doc;
  const put = (kind, id, data, at) => {
    const e = { kind, id, data, updatedAt: Math.max(at, doc.clock + 1), origin: doc.deviceId, deleted: false };
    doc.clock = e.updatedAt;
    doc.entities[k(kind, id)] = e;
    doc.outbox.push(k(kind, id));
  };
  for (const [id, at] of Object.entries(old.done || {})) put('block', id, { done: true, at }, at || Date.now());
  for (const [key, status] of Object.entries(old.topics || {})) {
    if (key in TOPIC_DEFAULTS && TOPIC_DEFAULTS[key] !== status) put('topic', key, { status }, Date.now());
  }
  for (const t of (old.todos || []).slice().reverse()) {
    const createdAt = parseInt(t.id, 36) || Date.now();
    put('todo', t.id, { text: t.text, subject: t.subject, done: Boolean(t.done), createdAt }, Date.now());
  }
  return doc;
}

let doc = load();
const listeners = new Set();

function save() {
  try { localStorage.setItem(KEY, JSON.stringify(doc)); } catch {}
}

function notify() { listeners.forEach((fn) => fn()); }

function get(kind, id) {
  const e = doc.entities[k(kind, id)];
  return e && !e.deleted ? e : null;
}

function write(kind, id, data, { deleted = false, quiet = false } = {}) {
  const updatedAt = Math.max(Date.now(), doc.clock + 1);
  const e = { kind, id, data, updatedAt, origin: doc.deviceId, deleted };
  doc.clock = updatedAt;
  doc.entities[e.kind + ':' + e.id] = e;
  if (!doc.outbox.includes(k(kind, id))) doc.outbox.push(k(kind, id));
  save();
  if (!quiet) notify();
  store.onLocalChange?.();
}

const supersedes = (a, b) => !b || a.updatedAt > b.updatedAt || (a.updatedAt === b.updatedAt && a.origin > b.origin);

const todoList = () => Object.values(doc.entities)
  .filter((e) => e.kind === 'todo' && !e.deleted)
  .map((e) => ({ id: e.id, text: e.data.text || '', subject: e.data.subject || null, done: Boolean(e.data.done), createdAt: e.data.createdAt || e.updatedAt }))
  .sort((a, b) => b.createdAt - a.createdAt);

function writeTodo(t, opts) {
  write('todo', t.id, { text: t.text, subject: t.subject, done: t.done, createdAt: t.createdAt }, opts);
}

export const store = {
  onLocalChange: null,

  isDone: (id) => get('block', id)?.data.done === true,
  toggleDone(id) { write('block', id, { done: !store.isDone(id), at: Date.now() }); },

  topic: (subject, name) => get('topic', `${subject}/${name}`)?.data.status || TOPIC_DEFAULTS[`${subject}/${name}`] || 'none',
  cycleTopic(subject, name) { write('topic', `${subject}/${name}`, { status: CYCLE[store.topic(subject, name)] || 'none' }); },

  concepts: (sid) => get('cs', `${sid}/concepts`)?.data.v || CS_DEFAULTS[sid] || 'none',
  topicals: (sid) => get('cs', `${sid}/topicals`)?.data.v || 'none',
  notes: (sid) => get('cs', `${sid}/notes`)?.data.v || '',
  revised: (cpid) => get('cs', cpid)?.data.v === true,
  cycleConcepts(sid) { write('cs', `${sid}/concepts`, { v: CONCEPTS[(CONCEPTS.indexOf(store.concepts(sid)) + 1) % 3] }); },
  cycleTopicals(sid) { write('cs', `${sid}/topicals`, { v: TOPICALS[(TOPICALS.indexOf(store.topicals(sid)) + 1) % 3] }); },
  /** Typing in a notes box saves without re-rendering, so the caret stays put. */
  setNotes(sid, text) { if (text !== store.notes(sid)) write('cs', `${sid}/notes`, { v: text.slice(0, 2000) }, { quiet: true }); },
  toggleCheckpoint(cpid) { write('cs', cpid, { v: !store.revised(cpid) }); },

  todos: todoList,
  addTodo(text, subject) {
    writeTodo({ id: newId(), text: text.slice(0, 140), subject: subject || null, done: false, createdAt: Date.now() });
  },
  toggleTodo(id) {
    const t = todoList().find((x) => x.id === id);
    if (t) writeTodo({ ...t, done: !t.done });
  },
  removeTodo(id) {
    const t = todoList().find((x) => x.id === id);
    if (t) writeTodo(t, { deleted: true });
  },
  clearDoneTodos() { todoList().filter((t) => t.done).forEach((t) => writeTodo(t, { deleted: true, quiet: true })); notify(); },

  // Sync plumbing (used by sync.js).
  snapshot: () => ({ deviceId: doc.deviceId, since: doc.cursor, changes: doc.outbox.map((key) => doc.entities[key]).filter(Boolean) }),
  merge(sent, res) {
    const sentBy = Object.fromEntries(sent.map((e) => [k(e.kind, e.id), e]));
    doc.outbox = doc.outbox.filter((key) => {
      const s = sentBy[key];
      const cur = doc.entities[key];
      return !s || !cur || cur.updatedAt !== s.updatedAt || cur.origin !== s.origin;
    });
    let changed = false;
    for (const r of res.changes || []) {
      const key = k(r.kind, r.id);
      if (supersedes(r, doc.entities[key])) {
        if (JSON.stringify(doc.entities[key]) !== JSON.stringify(r)) changed = true;
        doc.entities[key] = r;
      }
      doc.clock = Math.max(doc.clock, r.updatedAt);
    }
    doc.cursor = Math.max(doc.cursor, res.rev || 0);
    doc.lastSyncAt = Date.now();
    doc.lastError = null;
    save();
    notify();
    return changed;
  },
  failed(message) { doc.lastError = message; save(); notify(); },
  syncStatus: () => ({ pending: doc.outbox.length, lastSyncAt: doc.lastSyncAt, lastError: doc.lastError, deviceId: doc.deviceId }),

  subscribe: (fn) => listeners.add(fn),
};
