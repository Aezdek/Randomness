import { SUBJECTS } from './data.js';
import { store } from './store.js';

const esc = (s) => String(s).replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));
const CHOICES = ['Maths', 'Physics', 'Comp Sci', 'Stats'];
const CHECK = '<svg viewBox="0 0 20 20" aria-hidden="true"><path d="M5 10.5l3.2 3.2L15 7" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"/></svg>';
const CROSS = '<svg viewBox="0 0 20 20" aria-hidden="true"><path d="M6 6l8 8M14 6l-8 8" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/></svg>';

export const draft = { text: '', subject: '' };

export function item(t) {
  const k = t.subject ? SUBJECTS[t.subject].key : 'none';
  return `<li class="row s-${k}${t.done ? ' is-done' : ''}">
    <button class="check" data-todo-toggle="${t.id}" aria-pressed="${t.done}" aria-label="${t.done ? 'Mark not done' : 'Mark done'}: ${esc(t.text)}">${CHECK}</button>
    <div class="row-body"><p class="row-task">${esc(t.text)}</p></div>
    <div class="row-end">
      ${t.subject ? `<span class="tag">${t.subject}</span>` : ''}
      <button class="icon-btn" data-todo-remove="${t.id}" aria-label="Delete: ${esc(t.text)}">${CROSS}</button>
    </div>
  </li>`;
}

export function todoView() {
  const all = store.todos();
  const open = all.filter((t) => !t.done);
  const done = all.filter((t) => t.done);
  return `<header class="head">
      <p class="head-date">To-do</p>
      <p class="head-sub">${all.length ? `${open.length} open, ${done.length} done` : 'Anything that isn’t a study block goes here.'}</p>
    </header>
    <form class="todo-form" data-todo-form autocomplete="off">
      <label class="sr" for="todo-text">New to-do</label>
      <input id="todo-text" name="text" class="field" placeholder="Print Maths 2023 paper 12" value="${esc(draft.text)}" maxlength="140" required>
      <div class="todo-form-row">
        <div class="chips" role="radiogroup" aria-label="Subject">
          ${['', ...CHOICES].map((s) => {
            const k = s ? SUBJECTS[s].key : 'none';
            return `<label class="chip s-${k}"><input type="radio" name="subject" value="${s}"${draft.subject === s ? ' checked' : ''}><span>${s || 'No subject'}</span></label>`;
          }).join('')}
        </div>
        <button class="btn btn--ink" type="submit">Add</button>
      </div>
    </form>
    ${open.length ? `<section class="group"><ul class="list">${open.map(item).join('')}</ul></section>` : all.length ? '<p class="empty">All clear. Add the next thing when it comes up.</p>' : '<p class="empty">Nothing yet. Add things like a question for your teacher, a paper to print, or a topic to ask about.</p>'}
    ${done.length ? `<section class="group"><h2 class="group-split"><span>Done</span><button class="link-btn" data-todo-clear>Clear ${done.length} done</button></h2><ul class="list">${done.map(item).join('')}</ul></section>` : ''}`;
}
