import { BLOCKS, EXAMS, SUBJECTS, TOPICS } from './data.js';
import { store } from './store.js';
import { item as todoItem } from './todo.js';
import { csTracker } from './tracker.js';
import { syncFooter } from './syncview.js';
import { at, daysBetween, duration, fmtDay, hhmm, isoDate, now } from './time.js';

const esc = (s) => String(s).replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));
const key = (subject) => SUBJECTS[subject].key;
const FIRST = BLOCKS[0].date;
const LAST = BLOCKS[BLOCKS.length - 1].date;
const TOTAL_DAYS = daysBetween(FIRST, LAST) + 1;

const CHECK = '<svg viewBox="0 0 20 20" aria-hidden="true"><path d="M5 10.5l3.2 3.2L15 7" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"/></svg>';

export function locate(t = now()) {
  const current = BLOCKS.find((b) => t >= at(b.date, b.slot.start) && t < at(b.date, b.slot.end));
  const next = BLOCKS.find((b) => at(b.date, b.slot.start) > t);
  return { current, next };
}

function row(b, { showDate = false } = {}) {
  const done = store.isDone(b.id);
  const meta = `${showDate ? fmtDay(b.date, { weekday: 'short', day: 'numeric', month: 'short' }) + ', ' : ''}${b.slot.name.toLowerCase()}, ${hhmm(b.slot.start)}–${hhmm(b.slot.end)}`;
  const control = b.checkable
    ? `<button class="check" data-toggle="${b.id}" aria-pressed="${done}" aria-label="${done ? 'Mark not done' : 'Mark done'}: ${esc(b.task)}">${CHECK}</button>`
    : '<span class="check check--rest" aria-hidden="true"></span>';
  return `<li class="row s-${key(b.subject)}${done ? ' is-done' : ''}${b.checkable ? '' : ' is-rest'}">
    ${control}
    <div class="row-body"><p class="row-task">${esc(b.task)}</p><p class="row-meta">${meta}</p></div>
    <span class="tag">${b.subject}</span>
  </li>`;
}

function hero(t) {
  const { current, next } = locate(t);
  const b = current || next;
  if (!b) {
    return `<section class="now now--over"><h1 class="now-task">That's every exam. Go sleep.</h1></section>`;
  }
  const start = at(b.date, b.slot.start);
  const end = at(b.date, b.slot.end);
  const done = store.isDone(b.id);
  let label, meta, fuse;
  if (current) {
    const left = end - t;
    label = `Now, ${b.slot.name.toLowerCase()}`;
    meta = `<span data-live="left">${duration(left)} left</span><span>ends ${hhmm(b.slot.end)}</span>`;
    fuse = left / (end - start);
  } else {
    const sameDay = b.date === isoDate(t);
    label = sameDay ? `Up next, ${hhmm(b.slot.start)}` : `Up next, ${fmtDay(b.date, { weekday: 'long' })} ${hhmm(b.slot.start)}`;
    meta = `<span data-live="left">starts in ${duration(start - t)}</span>`;
    fuse = 1;
  }
  const actions = b.checkable
    ? `<button class="btn btn--primary" data-toggle="${b.id}" aria-pressed="${done}">${done ? 'Done. Undo' : 'Mark done'}</button>`
    : '';
  return `<section class="now s-${key(b.subject)}${done ? ' is-done' : ''}" data-block="${b.id}">
    <p class="now-label"><span class="tag">${b.subject}</span>${label}</p>
    <h1 class="now-task">${esc(b.task)}</h1>
    <div class="fuse" role="progressbar" aria-label="Time left in block" aria-valuemin="0" aria-valuemax="100" aria-valuenow="${Math.round(fuse * 100)}"><span style="--left:${fuse.toFixed(4)}"></span></div>
    <p class="now-meta">${meta}</p>
    <div class="now-actions">${actions}<button class="btn" data-focus>Focus mode</button></div>
  </section>`;
}

function exams(t) {
  const today = isoDate(t);
  return `<ol class="exams">${EXAMS.map((e) => {
    const days = daysBetween(today, e.exam);
    const blocks = BLOCKS.filter((b) => b.subject === e.subject);
    const pct = blocks.length ? Math.round((blocks.filter((b) => store.isDone(b.id)).length / blocks.length) * 100) : 0;
    const when = days > 1 ? `${days} days` : days === 1 ? 'Tomorrow' : days === 0 ? 'Today' : 'Done';
    return `<li class="exam s-${e.key}${days < 0 ? ' is-past' : ''}">
      <p class="exam-name">${e.name}</p>
      <p class="exam-when">${when}</p>
      <p class="exam-date">${fmtDay(e.exam, { weekday: 'short', day: 'numeric', month: 'short' })}</p>
      <div class="meter" aria-label="${pct}% of ${e.name} blocks done"><span style="--v:${pct / 100}"></span></div>
    </li>`;
  }).join('')}</ol>`;
}

export function todayView() {
  const t = now();
  const today = isoDate(t);
  const dayN = Math.min(TOTAL_DAYS, Math.max(1, daysBetween(FIRST, today) + 1));
  const todays = BLOCKS.filter((b) => b.date === today);
  const missed = BLOCKS.filter((b) => b.checkable && b.subject !== 'Exam' && at(b.date, b.slot.end) <= t && !store.isDone(b.id));
  const doneToday = todays.filter((b) => b.checkable && store.isDone(b.id)).length;
  const countable = todays.filter((b) => b.checkable).length;

  return `<header class="head">
      <p class="head-date">${fmtDay(today)}</p>
      <p class="head-sub">Day ${dayN} of ${TOTAL_DAYS}${countable ? `, ${doneToday} of ${countable} blocks done` : ''}</p>
    </header>
    ${hero(t)}
    ${todays.length ? `<section class="group"><h2>Today</h2><ul class="list">${todays.map((b) => row(b)).join('')}</ul></section>` : ''}
    ${(() => {
      const open = store.todos().filter((x) => !x.done);
      return open.length ? `<section class="group"><h2>To-do</h2><ul class="list">${open.slice(0, 3).map(todoItem).join('')}</ul>${open.length > 3 ? `<a class="more" href="#todo">${open.length - 3} more in To-do</a>` : ''}</section>` : '';
    })()}
    ${missed.length ? `<section class="group group--missed"><h2>Catch up</h2><p class="hint">Blocks that ended without a tick. Fit them into a rest slot, or tick them if you did them.</p><ul class="list">${missed.map((b) => row(b, { showDate: true })).join('')}</ul></section>` : ''}
    <section class="group"><h2>Exams</h2>${exams(t)}</section>
    ${syncFooter()}`;
}

export function planView() {
  const today = isoDate(now());
  const dates = [...new Set(BLOCKS.map((b) => b.date))];
  const total = BLOCKS.filter((b) => b.checkable).length;
  const done = BLOCKS.filter((b) => b.checkable && store.isDone(b.id)).length;
  return `<header class="head">
      <p class="head-date">The plan</p>
      <p class="head-sub">${done} of ${total} blocks done</p>
      <div class="meter meter--wide"><span style="--v:${done / total}"></span></div>
    </header>
    ${dates.map((d) => {
      const blocks = BLOCKS.filter((b) => b.date === d);
      const exam = blocks.find((b) => b.subject === 'Exam');
      const next = EXAMS.find((e) => e.exam > d);
      const caption = exam ? exam.task.toLowerCase().replace(' exam', ' exam day').replace(/^./, (c) => c.toUpperCase())
        : next ? `${daysBetween(d, next.exam)} days to ${next.name}` : '';
      return `<section class="day${d === today ? ' is-today' : ''}${d < today ? ' is-past' : ''}${exam ? ' is-exam' : ''}" id="d-${d}">
        <h2 class="day-head"><span>${fmtDay(d, { weekday: 'short', day: 'numeric', month: 'short' })}</span><span class="day-cap">${d === today ? 'Today. ' : ''}${caption}</span></h2>
        <ul class="list">${blocks.map((b) => row(b)).join('')}</ul>
      </section>`;
    }).join('')}`;
}

const SYMBOL = { none: 'Not started', shaky: 'Shaky', done: 'Done' };

export function topicsView() {
  return `<header class="head">
      <p class="head-date">Topics</p>
      <p class="head-sub">Tap a topic to move it from not started, to shaky, to done.</p>
    </header>
    ${['Maths', 'Physics', 'Comp Sci', 'Stats'].map((subject) => {
      if (subject === 'Comp Sci') return csTracker();
      const list = TOPICS[subject];
      const score = list.reduce((n, [name]) => n + ({ done: 1, shaky: 0.5 }[store.topic(subject, name)] || 0), 0);
      return `<section class="group s-${key(subject)}">
        <h2 class="topic-head"><span>${SUBJECTS[subject].name}</span><span class="topic-score">${Math.round((score / list.length) * 100)}%</span></h2>
        <div class="meter"><span style="--v:${score / list.length}"></span></div>
        <ul class="topics">${list.map(([name]) => {
          const st = store.topic(subject, name);
          return `<li><button class="topic is-${st}" data-topic="${esc(subject)}|${esc(name)}"><span class="pip" aria-hidden="true"></span><span class="topic-name">${esc(name)}</span><span class="topic-state">${SYMBOL[st]}</span></button></li>`;
        }).join('')}</ul>
      </section>`;
    }).join('')}`;
}

export function focusView() {
  const t = now();
  const { current, next } = locate(t);
  const b = current || next;
  if (!b) return '';
  const end = current ? at(b.date, b.slot.end) : at(b.date, b.slot.start);
  return `<div class="focus-inner s-${key(b.subject)}">
    <p class="focus-label">${current ? 'Phone down. Until ' + hhmm(b.slot.end) + '.' : 'Starts at ' + hhmm(b.slot.start) + '.'}</p>
    <p class="focus-task">${esc(b.task)}</p>
    <p class="focus-clock">${current ? duration(end - t) + ' left' : 'in ' + duration(end - t)}</p>
    <button class="btn" data-unfocus>Leave focus mode</button>
  </div>`;
}
