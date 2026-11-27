import { DAYS } from './plan-data.js';

export const SUBJECTS = {
  'Maths':    { key: 'maths',   exam: '2026-12-06', name: 'Maths P1' },
  'Physics':  { key: 'physics', exam: '2026-12-09', name: 'Physics' },
  'Comp Sci': { key: 'cs',      exam: '2026-12-14', name: 'Comp Sci P1' },
  'Stats':    { key: 'stats',   exam: '2026-12-16', name: 'Stats S1' },
  'Exam':     { key: 'exam' },
  'Rest':     { key: 'rest' },
};

export const SLOTS = [
  { name: 'Morning',   start: 9,  end: 12 },
  { name: 'Afternoon', start: 14, end: 17 },
  { name: 'Evening',   start: 19, end: 22 },
];

export const BLOCKS = DAYS.flatMap(([date, items]) =>
  items.map(([subject, task], i) => ({
    id: `${date}-${i}`,
    date,
    slot: SLOTS[i],
    subject,
    task,
    checkable: subject !== 'Rest',
  }))
);

export const EXAMS = Object.entries(SUBJECTS)
  .filter(([, s]) => s.exam)
  .map(([subject, s]) => ({ subject, ...s }));

// Comp Sci is tracked chapter by chapter in cs-data.js (the AS 9618 tracker).
export const TOPICS = {
  'Maths': [
    ['Quadratics', 'done'],
    ['Functions', 'none'],
    ['Coordinate geometry', 'done'],
    ['Circular measure', 'done'],
    ['Trigonometry', 'shaky'],
  ],
  'Physics': [
    ['Kinematics', 'none'],
    ['Projectiles', 'none'],
    ['Dynamics', 'shaky'],
    ['Momentum', 'done'],
    ['Forces, density, pressure', 'none'],
    ['Work, energy, power', 'shaky'],
    ['Deformation of solids', 'none'],
  ],
  'Stats': [
    ['Representation of data', 'none'],
    ['Permutations and combinations', 'none'],
    ['Probability', 'none'],
    ['Discrete random variables', 'none'],
    ['Normal distribution', 'none'],
  ],
};
