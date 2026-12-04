import { useState, useEffect, useCallback } from 'react';
import { Link } from 'react-router-dom';
import { doctorApi, appointmentApi, errorMessage } from '../api/axios';
import { useAuth } from '../context/AuthContext';
import { Alert } from '../components/Alert';
import { todayIso, addDaysIso, formatDay, hhmm } from '../lib/dates';

const DAYS_SHOWN = 14;

export default function DoctorSearch() {
  const { user } = useAuth();
  const [doctors, setDoctors] = useState([]);
  const [loading, setLoading] = useState(true);
  const [filters, setFilters] = useState({ specialty: '', city: '' });
  const [listError, setListError] = useState('');

  const [doctor, setDoctor] = useState(null);
  const [date, setDate] = useState(todayIso());
  const [slots, setSlots] = useState([]);
  const [slotsLoading, setSlotsLoading] = useState(false);
  const [slot, setSlot] = useState('');
  const [reason, setReason] = useState('');
  const [booking, setBooking] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState(null);

  const search = useCallback(async (f) => {
    setLoading(true);
    setListError('');
    try {
      const params = {};
      if (f.specialty.trim()) params.specialty = f.specialty.trim();
      if (f.city.trim()) params.city = f.city.trim();
      const res = await doctorApi.search(params);
      setDoctors(res.data);
    } catch (err) {
      setListError(errorMessage(err, 'Could not load doctors.'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { search({ specialty: '', city: '' }); }, [search]);

  const loadSlots = useCallback(async (d, day) => {
    setSlot('');
    setSlots([]);
    setError('');
    setSlotsLoading(true);
    try {
      const res = await doctorApi.getSlots(d.id, day);
      setSlots(res.data.map(hhmm));
    } catch (err) {
      setError(errorMessage(err, 'Could not load free slots.'));
    } finally {
      setSlotsLoading(false);
    }
  }, []);

  const openDoctor = (d) => {
    setDoctor(d);
    setSuccess(null);
    const day = todayIso();
    setDate(day);
    loadSlots(d, day);
    setTimeout(() => document.getElementById('booking')?.scrollIntoView({ behavior: 'smooth', block: 'start' }), 0);
  };

  const pickDate = (day) => {
    setDate(day);
    loadSlots(doctor, day);
  };

  const handleBook = async () => {
    setBooking(true);
    setError('');
    try {
      const res = await appointmentApi.book({
        doctorId: doctor.id, date, startTime: slot, reasonForVisit: reason.trim() || null,
      });
      setSuccess(res.data);
      setReason('');
      loadSlots(doctor, date);
    } catch (err) {
      setError(errorMessage(err, 'Booking failed.'));
      if (err.response?.status === 409) loadSlots(doctor, date);
    } finally {
      setBooking(false);
    }
  };

  const today = todayIso();
  const days = Array.from({ length: DAYS_SHOWN }, (_, i) => addDaysIso(today, i));

  return (
    <div className="container page">
      <header className="page-head">
        <h1 className="page-title">Find a doctor</h1>
        <p className="page-subtitle">Search by specialty or city, then choose one of the doctor’s free slots.</p>
      </header>

      <form className="filters" onSubmit={(e) => { e.preventDefault(); search(filters); }} role="search">
        <div className="form-group">
          <label className="label" htmlFor="specialty">Specialty</label>
          <input id="specialty" className="input" placeholder="Cardiology, dermatology…" maxLength={100}
            value={filters.specialty} onChange={(e) => setFilters({ ...filters, specialty: e.target.value })} />
        </div>
        <div className="form-group">
          <label className="label" htmlFor="city">City</label>
          <input id="city" className="input" placeholder="Tunis, Sousse…" maxLength={100}
            value={filters.city} onChange={(e) => setFilters({ ...filters, city: e.target.value })} />
        </div>
        <button type="submit" className="btn btn-primary" disabled={loading}>{loading ? 'Searching…' : 'Search'}</button>
      </form>

      <Alert>{listError}</Alert>

      <div className={`search-layout ${doctor ? 'with-panel' : ''}`}>
        <section aria-label="Doctors">
          <p className="result-count" aria-live="polite">
            {loading ? 'Loading doctors…' : `${doctors.length} doctor${doctors.length === 1 ? '' : 's'} found`}
          </p>
          {!loading && doctors.length === 0 && (
            <div className="empty-state">
              <p>No doctor matches this search. Clear a filter or try a nearby city.</p>
            </div>
          )}
          <ul className="doctor-list">
            {doctors.map((d) => (
              <li key={d.id} className={`doctor-card ${doctor?.id === d.id ? 'active' : ''}`}>
                <div className="doctor-main">
                  <h2 className="doctor-name">Dr. {d.fullName}</h2>
                  <p className="doctor-specialty">{d.specialization}</p>
                  <p className="doctor-address">{d.clinicAddress}, {d.city}</p>
                  {d.bio && <p className="doctor-bio">{d.bio}</p>}
                </div>
                <dl className="doctor-facts">
                  <div><dt>Fee</dt><dd>{Number(d.consultationFee).toFixed(2)} TND</dd></div>
                  <div><dt>Visit</dt><dd>{d.slotDurationMinutes} min</dd></div>
                </dl>
                <button className="btn btn-primary" onClick={() => openDoctor(d)} aria-controls="booking">
                  See free slots
                </button>
              </li>
            ))}
          </ul>
        </section>

        {doctor && (
          <aside id="booking" className="booking-panel" aria-label={`Book with Dr. ${doctor.fullName}`}>
            <div className="booking-head">
              <div>
                <h2 className="panel-title">Dr. {doctor.fullName}</h2>
                <p className="doctor-specialty">{doctor.specialization}, {doctor.city}</p>
              </div>
              <button className="btn btn-ghost btn-sm" onClick={() => setDoctor(null)}>Close</button>
            </div>

            {success ? (
              <div className="booked">
                <Alert kind="success">
                  Request sent for {formatDay(success.appointmentDate, { weekday: 'long', day: 'numeric', month: 'long' })} at {hhmm(success.startTime)}.
                  The doctor will confirm it.
                </Alert>
                <div className="row-gap">
                  <Link to="/patient/appointments" className="btn btn-primary">View my appointments</Link>
                  <button className="btn btn-ghost" onClick={() => setSuccess(null)}>Book another slot</button>
                </div>
              </div>
            ) : (
              <>
                <h3 className="label">Day</h3>
                <div className="day-strip" role="group" aria-label="Choose a day">
                  {days.map((d) => (
                    <button key={d} type="button" className={`day-btn ${d === date ? 'selected' : ''}`}
                      aria-pressed={d === date} onClick={() => pickDate(d)}>
                      <span>{formatDay(d, { weekday: 'short' })}</span>
                      <strong>{formatDay(d, { day: 'numeric' })}</strong>
                    </button>
                  ))}
                </div>

                <h3 className="label">Free times on {formatDay(date, { weekday: 'long', day: 'numeric', month: 'long' })}</h3>
                {slotsLoading ? (
                  <p className="muted" role="status">Loading free slots…</p>
                ) : slots.length === 0 ? (
                  <p className="muted">No free slot this day. Pick another day above.</p>
                ) : (
                  <div className="slots-grid" role="group" aria-label="Free times">
                    {slots.map((s) => (
                      <button key={s} type="button" className={`slot-btn ${slot === s ? 'selected' : ''}`}
                        aria-pressed={slot === s} onClick={() => setSlot(s)}>{s}</button>
                    ))}
                  </div>
                )}

                <Alert>{error}</Alert>

                {slot && (
                  user?.role === 'PATIENT' ? (
                    <div className="confirm-box">
                      <div className="form-group">
                        <label className="label" htmlFor="reason">Reason for the visit <span className="optional">(optional)</span></label>
                        <textarea id="reason" className="input" rows={3} maxLength={500} value={reason}
                          onChange={(e) => setReason(e.target.value)} placeholder="Symptoms or what you want to discuss" />
                        <p className="hint">{reason.length}/500</p>
                      </div>
                      <button className="btn btn-accent btn-block" onClick={handleBook} disabled={booking}>
                        {booking ? 'Booking…' : `Book ${slot}, ${formatDay(date)}`}
                      </button>
                    </div>
                  ) : user ? (
                    <p className="muted">Doctor accounts cannot book. Log in with a patient account to book this slot.</p>
                  ) : (
                    <div className="row-gap">
                      <Link to="/login" state={{ from: { pathname: '/doctors' } }} className="btn btn-primary">Log in to book</Link>
                      <Link to="/register" className="btn btn-ghost">Create an account</Link>
                    </div>
                  )
                )}
              </>
            )}
          </aside>
        )}
      </div>
    </div>
  );
}
