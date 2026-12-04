import { Link } from 'react-router-dom';
import { useAuth, homeFor } from '../context/AuthContext';

const SAMPLE = ['09:00', '09:30', '10:00', '10:30', '11:00', '11:30'];

export default function Home() {
  const { user } = useAuth();

  return (
    <>
      <section className="hero">
        <div className="container hero-grid">
          <div>
            <h1 className="hero-title">Find a doctor.<br />Point to a time.<br />You’re booked.</h1>
            <p className="hero-lead">
              Doctor Pointera shows each doctor’s real free slots, so you choose a time that is actually
              open instead of calling the clinic.
            </p>
            <div className="hero-actions">
              <Link to="/doctors" className="btn btn-accent btn-lg">Find a doctor</Link>
              {user ? (
                <Link to={homeFor(user)} className="btn btn-on-dark btn-lg">
                  {user.role === 'DOCTOR' ? 'Open my schedule' : 'My appointments'}
                </Link>
              ) : (
                <Link to="/register" className="btn btn-on-dark btn-lg">Create an account</Link>
              )}
            </div>
            <p className="hero-ai">
              Or just describe it, in English, French or Derja: <Link to="/assistant">ask the booking assistant</Link>.
            </p>
          </div>

          <div className="hero-card" aria-hidden="true">
            <div className="hero-card-head">
              <strong>Dr. Sami Trabelsi</strong>
              <span>Cardiology, Tunis</span>
            </div>
            <div className="hero-card-day">Tomorrow</div>
            <div className="slots-grid">
              {SAMPLE.map((s, i) => (
                <span key={s} className={`slot-btn ${i === 2 ? 'selected' : ''} ${i === 1 ? 'taken' : ''}`}>{s}</span>
              ))}
            </div>
          </div>
        </div>
      </section>

      <section className="container how">
        <h2 className="section-title">How booking works</h2>
        <ol className="steps">
          <li>
            <h3>Search</h3>
            <p>Filter doctors by specialty and city. Fees and consultation length are shown up front.</p>
          </li>
          <li>
            <h3>Pick a free slot</h3>
            <p>Only open times are listed. Taken and past slots never appear, so there is no double booking.</p>
          </li>
          <li>
            <h3>Get confirmed</h3>
            <p>The doctor confirms your request. You can follow or cancel it from your appointments page.</p>
          </li>
        </ol>
      </section>

      {user?.role === 'DOCTOR' && (
        <section className="container">
          <div className="panel panel-note">
            <h2 className="panel-title">Your practice</h2>
            <p>Set your weekly hours once. Patients can then only book inside them.</p>
            <div className="row-gap">
              <Link to="/doctor/schedule" className="btn btn-primary">Open schedule</Link>
              <Link to="/doctor/profile" className="btn btn-ghost">Edit profile & hours</Link>
            </div>
          </div>
        </section>
      )}
    </>
  );
}
