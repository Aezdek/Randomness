const params = new URLSearchParams(location.search);
const fake = params.get('now');
const offset = fake ? new Date(fake).getTime() - Date.now() : 0;

export const now = () => new Date(Date.now() + offset);

export const isoDate = (d) =>
  `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;

export const parseDate = (iso) => {
  const [y, m, d] = iso.split('-').map(Number);
  return new Date(y, m - 1, d);
};

export const at = (iso, hour) => {
  const d = parseDate(iso);
  d.setHours(hour, 0, 0, 0);
  return d;
};

export const daysBetween = (fromIso, toIso) =>
  Math.round((parseDate(toIso) - parseDate(fromIso)) / 86400000);

export function duration(ms) {
  const mins = Math.max(0, Math.ceil(ms / 60000));
  const h = Math.floor(mins / 60);
  const m = mins % 60;
  if (h && m) return `${h} h ${m} min`;
  if (h) return `${h} h`;
  return `${m} min`;
}

export const hhmm = (hour) => `${String(hour).padStart(2, '0')}:00`;

export const fmtDay = (iso, opts = { weekday: 'long', day: 'numeric', month: 'long' }) =>
  parseDate(iso).toLocaleDateString('en-GB', opts);
