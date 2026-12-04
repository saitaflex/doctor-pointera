// All dates are handled as local calendar dates (YYYY-MM-DD) to avoid UTC off-by-one bugs.

export function todayIso() {
  return toIso(new Date());
}

export function addDaysIso(iso, days) {
  const d = parseIso(iso);
  d.setDate(d.getDate() + days);
  return toIso(d);
}

export function toIso(d) {
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${d.getFullYear()}-${m}-${day}`;
}

export function parseIso(iso) {
  const [y, m, d] = iso.split('-').map(Number);
  return new Date(y, m - 1, d);
}

export function formatDay(iso, opts = { weekday: 'short', day: 'numeric', month: 'short' }) {
  return parseIso(iso).toLocaleDateString('en-GB', opts);
}

/** "09:00:00" -> "09:00" */
export function hhmm(time) {
  return time ? time.slice(0, 5) : '';
}

export function startsAt(appt) {
  const d = parseIso(appt.appointmentDate);
  const [h, min] = hhmm(appt.startTime).split(':').map(Number);
  d.setHours(h, min, 0, 0);
  return d;
}
