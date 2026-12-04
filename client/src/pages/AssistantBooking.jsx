import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { assistantApi, appointmentApi, errorMessage } from '../api/axios';
import { useAuth } from '../context/AuthContext';
import { Orb } from '../components/Orb';
import { Alert } from '../components/Alert';
import { formatDay, hhmm } from '../lib/dates';

const EXAMPLES = [
  'My son has had a fever since yesterday, any paediatrician tomorrow morning?',
  "J'ai des plaques rouges sur la peau, un dermatologue à Tunis cette semaine",
  '3andi wja3 fi sadri ki njari, nheb rendez-vous ghodwa ba3d el dhohr',
];

const TIME_LABEL = { morning: 'Morning', afternoon: 'Afternoon', evening: 'Evening' };

function Understood({ u }) {
  if (!u) return null;
  const chips = [];
  if (u.specialty) chips.push(u.specialty);
  if (u.doctorName) chips.push(`Dr. ${u.doctorName}`);
  if (u.city) chips.push(u.city);
  if (u.dateFrom) {
    chips.push(u.dateFrom === u.dateTo ? formatDay(u.dateFrom) : `${formatDay(u.dateFrom)} to ${formatDay(u.dateTo)}`);
  }
  if (u.exactTime) chips.push(`Around ${hhmm(u.exactTime)}`);
  else if (TIME_LABEL[u.timeOfDay]) chips.push(TIME_LABEL[u.timeOfDay]);
  if (!chips.length) return null;
  return (
    <ul className="chips" aria-label="What the assistant understood">
      {chips.map((c) => <li key={c} className="chip">{c}</li>)}
    </ul>
  );
}

export default function AssistantBooking() {
  const { user } = useAuth();
  const [enabled, setEnabled] = useState(null);
  const [turns, setTurns] = useState([]);           // { role, content, data? }
  const [input, setInput] = useState('');
  const [thinking, setThinking] = useState(false);
  const [error, setError] = useState('');
  const [booking, setBooking] = useState(null);     // key of proposal being booked
  const [booked, setBooked] = useState(null);
  const endRef = useRef(null);

  useEffect(() => {
    assistantApi.status().then((r) => setEnabled(r.data.enabled)).catch(() => setEnabled(false));
  }, []);

  useEffect(() => { endRef.current?.scrollIntoView({ behavior: 'smooth', block: 'end' }); }, [turns, thinking, booked]);

  const send = async (text) => {
    const content = text.trim();
    if (!content || thinking) return;
    setError('');
    setBooked(null);
    const next = [...turns, { role: 'user', content }];
    setTurns(next);
    setInput('');
    setThinking(true);
    try {
      // Only the last 12 turns, text only: the server is stateless.
      const history = next.slice(-12).map(({ role, content: c }) => ({ role, content: c.slice(0, 600) }));
      const res = await assistantApi.booking(history);
      setTurns([...next, { role: 'assistant', content: res.data.reply, data: res.data }]);
    } catch (err) {
      setError(errorMessage(err, 'The assistant could not answer.'));
    } finally {
      setThinking(false);
    }
  };

  const confirm = async (p, key) => {
    setBooking(key);
    setError('');
    try {
      const res = await appointmentApi.book({
        doctorId: p.doctor.id, date: p.date, startTime: hhmm(p.startTime), reasonForVisit: p.reasonForVisit || null,
      });
      setBooked(res.data);
    } catch (err) {
      setError(errorMessage(err, 'Booking failed.'));
    } finally {
      setBooking(null);
    }
  };

  const lastAssistantIndex = turns.map((t) => t.role).lastIndexOf('assistant');
  const orbState = thinking ? 'thinking' : error ? 'error' : booked ? 'results' : input ? 'typing' : turns.length ? 'results' : 'idle';
  const canUse = user?.role === 'PATIENT';

  return (
    <div className="container page assistant-page">
      <section className="assistant-intro">
        <Orb state={orbState} className="assistant-orb" />
        <div>
          <h1 className="page-title">Describe it, we book it</h1>
          <p className="page-subtitle">
            Write what you need in English, French, Arabic or Derja. The assistant picks the right kind of doctor,
            finds a real free slot and fills in the booking. You confirm with one click.
          </p>
        </div>
      </section>

      {enabled === false && (
        <div className="panel panel-note">
          <p>The assistant is switched off right now. You can still book in a few clicks.</p>
          <Link to="/doctors" className="btn btn-primary">Find a doctor</Link>
        </div>
      )}

      {enabled && !canUse && (
        <div className="panel panel-note">
          {user ? (
            <p>The assistant books for patients. Log in with a patient account to use it.</p>
          ) : (
            <>
              <p>Log in as a patient so the assistant can book for you.</p>
              <div className="row-gap">
                <Link to="/login" state={{ from: { pathname: '/assistant' } }} className="btn btn-primary">Log in</Link>
                <Link to="/register" className="btn btn-ghost">Create an account</Link>
              </div>
            </>
          )}
        </div>
      )}

      {enabled && canUse && (
        <>
          <div className="chat" aria-live="polite">
            {turns.length === 0 && (
              <div className="examples">
                <p className="muted">Try one of these:</p>
                {EXAMPLES.map((e) => (
                  <button key={e} type="button" className="example" dir="auto" onClick={() => send(e)}>{e}</button>
                ))}
              </div>
            )}

            {turns.map((t, i) => (
              <div key={i} className={`bubble bubble-${t.role}`}>
                {t.data?.urgent && <div className="urgent" role="alert">Possible emergency</div>}
                <p dir="auto" className="pre">{t.content}</p>
                {t.data && <Understood u={t.data.understood} />}
                {t.data?.proposals?.length > 0 && (
                  <ul className="proposals">
                    {t.data.proposals.map((p, j) => {
                      const key = `${i}-${j}`;
                      const stale = i !== lastAssistantIndex;
                      return (
                        <li key={key} className={`proposal ${j === 0 ? 'best' : ''}`}>
                          <div className="proposal-when">
                            <strong>{hhmm(p.startTime)}</strong>
                            <span>{formatDay(p.date, { weekday: 'short', day: 'numeric', month: 'short' })}</span>
                          </div>
                          <div className="proposal-who">
                            <strong>Dr. {p.doctor.fullName}</strong>
                            <span className="muted">{p.doctor.specialization}, {p.doctor.clinicAddress}, {p.doctor.city}</span>
                            <span className="muted">{Number(p.doctor.consultationFee).toFixed(2)} TND, {p.doctor.slotDurationMinutes} min</span>
                          </div>
                          <button className={`btn ${j === 0 ? 'btn-accent' : 'btn-ghost'} btn-sm`}
                            disabled={stale || booking !== null || booked !== null}
                            onClick={() => confirm(p, key)}>
                            {booking === key ? 'Booking…' : 'Book this'}
                          </button>
                        </li>
                      );
                    })}
                  </ul>
                )}
                {t.data?.proposals?.length > 0 && t.data.proposals[0].reasonForVisit && (
                  <p className="hint" dir="auto">Reason sent to the doctor: “{t.data.proposals[0].reasonForVisit}”</p>
                )}
              </div>
            ))}

            {thinking && (
              <div className="bubble bubble-assistant" role="status">
                <p className="muted">Looking for the right doctor and a free slot…</p>
              </div>
            )}

            {booked && (
              <div className="bubble bubble-assistant">
                <Alert kind="success">
                  Booked: Dr. {booked.doctorName}, {formatDay(booked.appointmentDate, { weekday: 'long', day: 'numeric', month: 'long' })} at {hhmm(booked.startTime)}.
                  The doctor will confirm it.
                </Alert>
                <Link to="/patient/appointments" className="btn btn-primary btn-sm">View my appointments</Link>
              </div>
            )}
            <div ref={endRef} />
          </div>

          <Alert>{error}</Alert>

          <form className="composer" onSubmit={(e) => { e.preventDefault(); send(input); }}>
            <label htmlFor="ask" className="sr-only">Describe what you need</label>
            <textarea id="ask" className="input" rows={2} maxLength={600} dir="auto" value={input}
              placeholder={turns.length ? 'Reply or change something: “rather Monday”, “in Sousse”…' : 'What do you need, and when?'}
              onChange={(e) => setInput(e.target.value)}
              onKeyDown={(e) => { if (e.key === 'Enter' && !e.shiftKey) { e.preventDefault(); send(input); } }} />
            <button type="submit" className="btn btn-primary" disabled={thinking || !input.trim()}>Send</button>
          </form>
          <p className="hint privacy">
            Your message is sent to Google Gemini only to understand it; your name and email are not.
            Avoid ID or card numbers. For an emergency call 190.
          </p>
        </>
      )}
    </div>
  );
}
