import { CS_CHAPTERS } from './cs-data.js';
import { store } from './store.js';

const esc = (s) => String(s).replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));
const CONCEPTS = { none: 'Not started', revising: 'Revising', clear: 'Clear' };
const TOPICALS = { none: 'Not started', progress: 'In progress', done: 'Done' };
const LEVEL = { none: 0, revising: 1, clear: 2, progress: 1, done: 2 };
const WEIGHT = { HIGH: 'exam', MEDIUM: 'physics', CORE: 'cs', STANDARD: 'none' };
const CHECK = '<svg viewBox="0 0 20 20" aria-hidden="true"><path d="M5 10.5l3.2 3.2L15 7" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"/></svg>';

/** UI-only state: which chapters are open and which notes boxes are being edited. */
export const trackerUi = { open: new Set(), editing: new Set() };

const subs = (ch) => ch.items.filter((i) => i.name);
const score = (list) => list.length ? list.reduce((n, s) => n + LEVEL[store.concepts(s.id)] / 2 + LEVEL[store.topicals(s.id)] / 2, 0) / (2 * list.length) : 0;

function chip(kind, label, value, level, data) {
  return `<button class="chip-state${level ? ' is-on' : ''}${level === 2 ? ' is-full' : ''} c-${kind}" ${data} aria-label="${label}: ${value}"><span>${label}</span>${value}</button>`;
}

function subtopic(s) {
  const c = store.concepts(s.id);
  const t = store.topicals(s.id);
  const notes = store.notes(s.id);
  const editing = trackerUi.editing.has(s.id);
  return `<li class="sub">
    <div class="sub-head"><span class="pip-wrap is-${{ none: 'none', revising: 'shaky', clear: 'done' }[c]}"><span class="pip" aria-hidden="true"></span></span><p>${esc(s.id.split('.')[1])}. ${esc(s.name)}</p></div>
    <div class="sub-chips">
      ${chip('cs', 'Concepts', CONCEPTS[c], LEVEL[c], `data-cs-concepts="${s.id}"`)}
      ${chip('stats', 'Topicals', TOPICALS[t], LEVEL[t], `data-cs-topicals="${s.id}"`)}
      <button class="chip-state" data-cs-notes="${s.id}" aria-expanded="${editing}"><span>Notes</span>${notes ? 'Edit' : 'Add'}</button>
    </div>
    ${editing
      ? `<div class="sub-notes"><label class="sr" for="n-${s.id}">Notes and weak areas</label><textarea id="n-${s.id}" class="field field--notes" data-notes-for="${s.id}" maxlength="2000" placeholder="What do you keep getting wrong?">${esc(notes)}</textarea><button class="link-btn" data-cs-notes="${s.id}">Done</button></div>`
      : notes ? `<p class="sub-note">${esc(notes)}</p>` : ''}
  </li>`;
}

function checkpoint(cp) {
  const on = store.revised(cp.id);
  const range = cp.checkpoint.replace('Review subtopics ', '');
  return `<li class="checkpoint">
    <button class="check" data-cs-cp="${cp.id}" aria-pressed="${on}" aria-label="Revision checkpoint, subtopics ${range}">${CHECK}</button>
    <div><p class="checkpoint-title">Revision checkpoint</p><p class="row-meta">${esc(cp.checkpoint)}${on ? '. Revised.' : ' before moving on.'}</p></div>
  </li>`;
}

function chapter(ch) {
  const list = subs(ch);
  const open = trackerUi.open.has(ch.num);
  const clear = list.filter((s) => store.concepts(s.id) === 'clear').length;
  const done = list.filter((s) => store.topicals(s.id) === 'done').length;
  const weight = ch.weight[0] + ch.weight.slice(1).toLowerCase();
  return `<section class="chapter">
    <button class="chapter-head" data-cs-open="${ch.num}" aria-expanded="${open}">
      <span class="chapter-title">Ch ${ch.num}. ${esc(ch.name)}</span>
      <span class="tag s-${WEIGHT[ch.weight]}">${weight}</span>
      <svg class="chev" viewBox="0 0 16 16" aria-hidden="true"><path d="M3 6l5 5 5-5" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/></svg>
      <span class="row-meta chapter-meta">${clear}/${list.length} clear, ${done}/${list.length} topicals done</span>
      <span class="meter chapter-meter"><span style="--v:${score(list)}"></span></span>
    </button>
    ${open ? `<p class="chapter-note">${esc(ch.note[0].toUpperCase() + ch.note.slice(1))}</p><ul class="subs">${ch.items.map((i) => (i.name ? subtopic(i) : checkpoint(i))).join('')}</ul>` : ''}
  </section>`;
}

export function csTracker() {
  const all = CS_CHAPTERS.flatMap(subs);
  const s = score(all);
  const clear = all.filter((x) => store.concepts(x.id) === 'clear').length;
  const done = all.filter((x) => store.topicals(x.id) === 'done').length;
  return `<section class="group s-cs tracker">
    <h2 class="topic-head"><span>Comp Sci 9618</span><span class="topic-score">${Math.round(s * 100)}%</span></h2>
    <div class="meter"><span style="--v:${s}"></span></div>
    <p class="hint">${clear} of ${all.length} subtopics clear, ${done} with topicals done. Tap Concepts or Topicals to move them on.</p>
    ${[1, 2].map((p) => `<p class="paper">${p === 1 ? 'Paper 1, Theory Fundamentals' : 'Paper 2, Problem-solving and Programming'}</p>${CS_CHAPTERS.filter((c) => c.paper === p).map(chapter).join('')}`).join('')}
  </section>`;
}
