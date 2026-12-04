import { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import { appointmentApi, errorMessage } from '../api/axios';
import { StatusBadge } from '../components/StatusBadge';
import { Modal } from '../components/Modal';
import { Alert } from '../components/Alert';
import { formatDay, hhmm, startsAt } from '../lib/dates';

export default function PatientDashboard() {
  const [appointments, setAppointments] = useState([]);
  const [loading, setLoading] = useState(true);
  const [tab, setTab] = useState('upcoming');
  const [error, setError] = useState('');
  const [toCancel, setToCancel] = useState(null);
  const [notes, setNotes] = useState(null);
  const [busy, setBusy] = useState(false);

  const load = async () => {
    setLoading(true);
    try {
      const res = await appointmentApi.getMine();
      setAppointments(res.data);
      setError('');
    } catch (err) {
      setError(errorMessage(err, 'Could not load your appointments.'));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { load(); }, []);

  const cancel = async () => {
    setBusy(true);
    try {
      await appointmentApi.updateStatus(toCancel.id, { status: 'CANCELLED' });
      setToCancel(null);
      load();
    } catch (err) {
      setError(errorMessage(err, 'Could not cancel the appointment.'));
      setToCancel(null);
    } finally {
      setBusy(false);
    }
  };

  const now = new Date();
  const isUpcoming = (a) => startsAt(a) >= now && (a.status === 'PENDING' || a.status === 'CONFIRMED');
  const upcoming = appointments.filter(isUpcoming).sort((a, b) => startsAt(a) - startsAt(b));
  const past = appointments.filter((a) => !isUpcoming(a));
  const list = tab === 'upcoming' ? upcoming : past;

  return (
    <div className="container page">
      <header className="page-head">
        <h1 className="page-title">My appointments</h1>
        <Link to="/doctors" className="btn btn-primary">Book a new appointment</Link>
      </header>

      <div className="tabs" role="tablist">
        <button role="tab" aria-selected={tab === 'upcoming'} className={`tab ${tab === 'upcoming' ? 'active' : ''}`}
          onClick={() => setTab('upcoming')}>Upcoming ({upcoming.length})</button>
        <button role="tab" aria-selected={tab === 'past'} className={`tab ${tab === 'past' ? 'active' : ''}`}
          onClick={() => setTab('past')}>History ({past.length})</button>
      </div>

      <Alert>{error}</Alert>

      {loading ? (
        <div className="loading" role="status">Loading appointments…</div>
      ) : list.length === 0 ? (
        <div className="empty-state">
          <p>{tab === 'upcoming' ? 'You have no upcoming appointment.' : 'Your past and cancelled appointments will show here.'}</p>
          {tab === 'upcoming' && <Link to="/doctors" className="btn btn-primary">Find a doctor</Link>}
        </div>
      ) : (
        <ul className="appt-list">
          {list.map((a) => (
            <li key={a.id} className={`appt appt-${a.status.toLowerCase()}`}>
              <div className="appt-when">
                <strong>{formatDay(a.appointmentDate, { day: 'numeric', month: 'short' })}</strong>
                <span>{hhmm(a.startTime)}–{hhmm(a.endTime)}</span>
              </div>
              <div className="appt-what">
                <h2 className="appt-title">Dr. {a.doctorName}</h2>
                <p className="muted">{a.doctorSpecialization}, {a.clinicAddress}, {a.city}</p>
                {a.reasonForVisit && <p className="appt-reason">{a.reasonForVisit}</p>}
              </div>
              <div className="appt-side">
                <StatusBadge status={a.status} />
                <div className="row-gap">
                  {a.doctorNotes && <button className="btn btn-ghost btn-sm" onClick={() => setNotes(a)}>Read doctor’s notes</button>}
                  {tab === 'upcoming' && <button className="btn btn-danger-ghost btn-sm" onClick={() => setToCancel(a)}>Cancel</button>}
                </div>
              </div>
            </li>
          ))}
        </ul>
      )}

      {toCancel && (
        <Modal title="Cancel this appointment?" onClose={() => setToCancel(null)}
          actions={<>
            <button className="btn btn-ghost" onClick={() => setToCancel(null)}>Keep it</button>
            <button className="btn btn-danger" onClick={cancel} disabled={busy}>{busy ? 'Cancelling…' : 'Cancel appointment'}</button>
          </>}>
          <p>Dr. {toCancel.doctorName}, {formatDay(toCancel.appointmentDate, { weekday: 'long', day: 'numeric', month: 'long' })} at {hhmm(toCancel.startTime)}. The slot will be released to other patients.</p>
        </Modal>
      )}

      {notes && (
        <Modal title={`Notes from Dr. ${notes.doctorName}`} onClose={() => setNotes(null)}
          actions={<button className="btn btn-primary" onClick={() => setNotes(null)}>Close</button>}>
          <p className="pre">{notes.doctorNotes}</p>
        </Modal>
      )}
    </div>
  );
}
