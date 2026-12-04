import { useState, useEffect, useCallback } from 'react';
import { Link } from 'react-router-dom';
import { appointmentApi, doctorApi, errorMessage } from '../api/axios';
import { StatusBadge } from '../components/StatusBadge';
import { Modal } from '../components/Modal';
import { Alert } from '../components/Alert';
import { todayIso, addDaysIso, formatDay, hhmm, startsAt } from '../lib/dates';

export default function DoctorDashboard() {
  const [hasProfile, setHasProfile] = useState(null);
  const [date, setDate] = useState(todayIso());
  const [appointments, setAppointments] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [completing, setCompleting] = useState(null);
  const [notes, setNotes] = useState('');
  const [viewNotes, setViewNotes] = useState(null);
  const [busyId, setBusyId] = useState(null);

  useEffect(() => {
    doctorApi.getMyProfile().then(() => setHasProfile(true)).catch(() => setHasProfile(false));
  }, []);

  const load = useCallback(async (day) => {
    setLoading(true);
    try {
      const res = await appointmentApi.getDoctorSchedule(day);
      setAppointments(res.data);
      setError('');
    } catch (err) {
      setError(errorMessage(err, 'Could not load the schedule.'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { if (hasProfile) load(date); }, [hasProfile, date, load]);

  const changeStatus = async (appt, status, doctorNotes) => {
    setBusyId(appt.id);
    try {
      await appointmentApi.updateStatus(appt.id, { status, doctorNotes });
      setCompleting(null);
      setNotes('');
      load(date);
    } catch (err) {
      setError(errorMessage(err, 'Could not update the appointment.'));
    } finally {
      setBusyId(null);
    }
  };

  if (hasProfile === null) return <div className="loading" role="status">Loading…</div>;
  if (hasProfile === false) {
    return (
      <div className="container page">
        <div className="panel panel-note">
          <h1 className="panel-title">Set up your profile first</h1>
          <p>Patients can find you once your specialty, clinic address, fee and weekly hours are saved.</p>
          <Link to="/doctor/profile" className="btn btn-primary">Set up profile & hours</Link>
        </div>
      </div>
    );
  }

  const pending = appointments.filter((a) => a.status === 'PENDING').length;
  const now = new Date();

  return (
    <div className="container page">
      <header className="page-head">
        <div>
          <h1 className="page-title">Schedule</h1>
          <p className="page-subtitle">
            {formatDay(date, { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' })}
            {pending > 0 && `, ${pending} request${pending > 1 ? 's' : ''} to confirm`}
          </p>
        </div>
        <div className="date-nav">
          <button className="btn btn-ghost btn-sm" onClick={() => setDate(addDaysIso(date, -1))} aria-label="Previous day">Previous</button>
          <input type="date" className="input input-date" value={date} aria-label="Date"
            onChange={(e) => e.target.value && setDate(e.target.value)} />
          <button className="btn btn-ghost btn-sm" onClick={() => setDate(addDaysIso(date, 1))} aria-label="Next day">Next</button>
          {date !== todayIso() && <button className="btn btn-ghost btn-sm" onClick={() => setDate(todayIso())}>Today</button>}
        </div>
      </header>

      <Alert>{error}</Alert>

      {loading ? (
        <div className="loading" role="status">Loading schedule…</div>
      ) : appointments.length === 0 ? (
        <div className="empty-state"><p>No appointment on this day.</p></div>
      ) : (
        <ul className="appt-list">
          {appointments.map((a) => (
            <li key={a.id} className={`appt appt-${a.status.toLowerCase()}`}>
              <div className="appt-when">
                <strong>{hhmm(a.startTime)}</strong>
                <span>to {hhmm(a.endTime)}</span>
              </div>
              <div className="appt-what">
                <h2 className="appt-title">{a.patientName}</h2>
                <p className="muted">
                  <a href={`mailto:${a.patientEmail}`}>{a.patientEmail}</a>
                  {a.patientPhone && <>, <a href={`tel:${a.patientPhone}`}>{a.patientPhone}</a></>}
                </p>
                {a.reasonForVisit && <p className="appt-reason">{a.reasonForVisit}</p>}
              </div>
              <div className="appt-side">
                <StatusBadge status={a.status} />
                <div className="row-gap">
                  {a.status === 'PENDING' && (
                    <>
                      <button className="btn btn-primary btn-sm" disabled={busyId === a.id}
                        onClick={() => changeStatus(a, 'CONFIRMED')}>Confirm</button>
                      <button className="btn btn-danger-ghost btn-sm" disabled={busyId === a.id}
                        onClick={() => changeStatus(a, 'CANCELLED')}>Decline</button>
                    </>
                  )}
                  {a.status === 'CONFIRMED' && (
                    <>
                      <button className="btn btn-primary btn-sm" disabled={startsAt(a) > now}
                        title={startsAt(a) > now ? 'Available once the visit has started' : undefined}
                        onClick={() => { setCompleting(a); setNotes(''); }}>Mark as done</button>
                      <button className="btn btn-danger-ghost btn-sm" disabled={busyId === a.id}
                        onClick={() => changeStatus(a, 'CANCELLED')}>Cancel</button>
                    </>
                  )}
                  {a.status === 'COMPLETED' && a.doctorNotes && (
                    <button className="btn btn-ghost btn-sm" onClick={() => setViewNotes(a)}>Read notes</button>
                  )}
                </div>
              </div>
            </li>
          ))}
        </ul>
      )}

      {completing && (
        <Modal title={`Visit with ${completing.patientName}`} onClose={() => setCompleting(null)}
          actions={<>
            <button className="btn btn-ghost" onClick={() => setCompleting(null)}>Back</button>
            <button className="btn btn-primary" disabled={busyId === completing.id}
              onClick={() => changeStatus(completing, 'COMPLETED', notes.trim() || null)}>Mark as done</button>
          </>}>
          <label className="label" htmlFor="notes">Visit summary for the patient <span className="optional">(optional)</span></label>
          <textarea id="notes" className="input" rows={5} maxLength={2000} value={notes} onChange={(e) => setNotes(e.target.value)} />
          <p className="hint">{notes.length}/2000. The patient can read this summary.</p>
        </Modal>
      )}

      {viewNotes && (
        <Modal title={`Notes for ${viewNotes.patientName}`} onClose={() => setViewNotes(null)}
          actions={<button className="btn btn-primary" onClick={() => setViewNotes(null)}>Close</button>}>
          <p className="pre">{viewNotes.doctorNotes}</p>
        </Modal>
      )}
    </div>
  );
}
