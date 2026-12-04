import { useState, useEffect } from 'react';
import { doctorApi, errorMessage } from '../api/axios';
import { Alert } from '../components/Alert';
import { hhmm } from '../lib/dates';

const DAYS = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'];
const dayLabel = (d) => d.charAt(0) + d.slice(1).toLowerCase();
const EMPTY = { specialization: '', clinicAddress: '', city: '', consultationFee: '', bio: '', slotDurationMinutes: 30 };

/** Client-side mirror of the server rules, so the doctor sees problems before saving. */
function validateHours(windows) {
  for (const day of DAYS) {
    const list = windows.filter((w) => w.dayOfWeek === day).sort((a, b) => a.startTime.localeCompare(b.startTime));
    for (let i = 0; i < list.length; i++) {
      if (list[i].startTime >= list[i].endTime) return `${dayLabel(day)}: the start time must be before the end time.`;
      if (i > 0 && list[i].startTime < list[i - 1].endTime) return `${dayLabel(day)}: two time ranges overlap.`;
    }
  }
  return '';
}

export default function ProfileSetup() {
  const [form, setForm] = useState(EMPTY);
  const [hours, setHours] = useState([]);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  useEffect(() => {
    (async () => {
      try {
        const p = (await doctorApi.getMyProfile()).data;
        setForm({
          specialization: p.specialization, clinicAddress: p.clinicAddress, city: p.city,
          consultationFee: p.consultationFee, bio: p.bio || '', slotDurationMinutes: p.slotDurationMinutes,
        });
        const a = (await doctorApi.getMyAvailability()).data;
        setHours(a.map((w) => ({ ...w, startTime: hhmm(w.startTime), endTime: hhmm(w.endTime) })));
      } catch (err) {
        if (err.response?.status !== 404) setError(errorMessage(err));
      } finally {
        setLoading(false);
      }
    })();
  }, []);

  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });

  const addRange = (day) => {
    const last = hours.filter((w) => w.dayOfWeek === day).sort((a, b) => a.endTime.localeCompare(b.endTime)).pop();
    const range = last ? { startTime: '14:00', endTime: '17:00' } : { startTime: '09:00', endTime: '12:00' };
    setHours([...hours, { dayOfWeek: day, ...range }]);
  };
  const updateRange = (idx, field, value) => setHours(hours.map((w, i) => (i === idx ? { ...w, [field]: value } : w)));
  const removeRange = (idx) => setHours(hours.filter((_, i) => i !== idx));

  const copyMondayToWeekdays = () => {
    const monday = hours.filter((w) => w.dayOfWeek === 'MONDAY');
    const others = hours.filter((w) => !['TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY'].includes(w.dayOfWeek));
    const copies = ['TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY'].flatMap((d) => monday.map((w) => ({ ...w, dayOfWeek: d })));
    setHours([...others, ...copies]);
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSuccess('');
    const hoursError = validateHours(hours);
    if (hoursError) { setError(hoursError); return; }
    setSaving(true);
    try {
      await doctorApi.saveMyProfile({
        specialization: form.specialization.trim(),
        clinicAddress: form.clinicAddress.trim(),
        city: form.city.trim(),
        consultationFee: Number(form.consultationFee),
        bio: form.bio.trim() || null,
        slotDurationMinutes: Number(form.slotDurationMinutes),
      });
      await doctorApi.setMyAvailability(hours);
      setSuccess('Profile and weekly hours saved. Patients can now book you.');
    } catch (err) {
      setError(errorMessage(err, 'Could not save your profile.'));
    } finally {
      setSaving(false);
    }
  };

  if (loading) return <div className="loading" role="status">Loading…</div>;

  return (
    <div className="container page narrow">
      <header className="page-head">
        <div>
          <h1 className="page-title">Profile & weekly hours</h1>
          <p className="page-subtitle">This is what patients see when they search. Bookings are only possible inside your hours.</p>
        </div>
      </header>

      <form onSubmit={handleSubmit} className="stack">
        <section className="panel">
          <h2 className="panel-title">Practice</h2>
          <div className="form-grid">
            <div className="form-group">
              <label className="label" htmlFor="specialization">Specialty</label>
              <input id="specialization" className="input" maxLength={100} value={form.specialization} onChange={set('specialization')} placeholder="Cardiology" required />
            </div>
            <div className="form-group">
              <label className="label" htmlFor="city">City</label>
              <input id="city" className="input" maxLength={100} value={form.city} onChange={set('city')} placeholder="Tunis" required />
            </div>
            <div className="form-group span-2">
              <label className="label" htmlFor="clinicAddress">Clinic address</label>
              <input id="clinicAddress" className="input" maxLength={255} value={form.clinicAddress} onChange={set('clinicAddress')} required />
            </div>
            <div className="form-group">
              <label className="label" htmlFor="fee">Consultation fee (TND)</label>
              <input id="fee" type="number" className="input" min="0.01" max="100000" step="0.01" value={form.consultationFee} onChange={set('consultationFee')} required />
            </div>
            <div className="form-group">
              <label className="label" htmlFor="slot">Visit length</label>
              <select id="slot" className="input" value={form.slotDurationMinutes} onChange={set('slotDurationMinutes')}>
                {[10, 15, 20, 30, 45, 60, 90, 120].map((m) => <option key={m} value={m}>{m} minutes</option>)}
              </select>
            </div>
            <div className="form-group span-2">
              <label className="label" htmlFor="bio">About you <span className="optional">(optional)</span></label>
              <textarea id="bio" className="input" rows={3} maxLength={1000} value={form.bio} onChange={set('bio')}
                placeholder="Experience, languages spoken, conditions you treat" />
            </div>
          </div>
        </section>

        <section className="panel">
          <div className="panel-row">
            <h2 className="panel-title">Weekly hours</h2>
            <button type="button" className="btn btn-ghost btn-sm" onClick={copyMondayToWeekdays}
              disabled={!hours.some((w) => w.dayOfWeek === 'MONDAY')}>Copy Monday to Tue–Fri</button>
          </div>
          <div className="week">
            {DAYS.map((day) => {
              const ranges = hours.map((w, idx) => ({ ...w, idx })).filter((w) => w.dayOfWeek === day);
              return (
                <div key={day} className="week-day">
                  <div className="week-day-name">{dayLabel(day)}</div>
                  <div className="week-ranges">
                    {ranges.length === 0 && <span className="muted">Closed</span>}
                    {ranges.map((w) => (
                      <div key={w.idx} className="range">
                        <input type="time" className="input input-time" value={w.startTime} aria-label={`${dayLabel(day)} start`}
                          onChange={(e) => updateRange(w.idx, 'startTime', e.target.value)} required />
                        <span aria-hidden="true">to</span>
                        <input type="time" className="input input-time" value={w.endTime} aria-label={`${dayLabel(day)} end`}
                          onChange={(e) => updateRange(w.idx, 'endTime', e.target.value)} required />
                        <button type="button" className="btn btn-danger-ghost btn-sm" onClick={() => removeRange(w.idx)}
                          aria-label={`Remove ${dayLabel(day)} ${w.startTime} to ${w.endTime}`}>Remove</button>
                      </div>
                    ))}
                  </div>
                  <button type="button" className="btn btn-ghost btn-sm" onClick={() => addRange(day)}>Add hours</button>
                </div>
              );
            })}
          </div>
        </section>

        <Alert>{error}</Alert>
        <Alert kind="success">{success}</Alert>

        <button type="submit" className="btn btn-primary btn-lg" disabled={saving}>
          {saving ? 'Saving…' : 'Save profile and hours'}
        </button>
      </form>
    </div>
  );
}
