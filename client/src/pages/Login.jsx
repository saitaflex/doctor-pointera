import { useState } from 'react';
import { Link, useNavigate, useLocation } from 'react-router-dom';
import { useAuth, homeFor } from '../context/AuthContext';
import { errorMessage } from '../api/axios';
import { Alert } from '../components/Alert';

// Seeded by the server's demo profile (DemoDataLoader). Hidden when VITE_DEMO_LOGIN=false (real deployments).
const DEMO_ENABLED = import.meta.env.VITE_DEMO_LOGIN !== 'false';
const DEMO_ACCOUNTS = [
  { role: 'Patient', name: 'Amira Ben Salah', hint: 'Book, use the AI assistant', email: 'patient@demo.tn' },
  { role: 'Doctor', name: 'Dr. Sami Trabelsi', hint: 'Cardiology, schedule and requests', email: 'dr.trabelsi@demo.tn' },
];
const DEMO_PASSWORD = 'Demo1234';

export default function Login() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [form, setForm] = useState({ email: '', password: '' });
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  const signIn = async (credentials) => {
    setError('');
    setLoading(true);
    try {
      const user = await login(credentials);
      navigate(location.state?.from?.pathname || homeFor(user), { replace: true });
    } catch (err) {
      setError(errorMessage(err, 'Invalid email or password'));
    } finally {
      setLoading(false);
    }
  };

  const handleSubmit = (e) => {
    e.preventDefault();
    signIn(form);
  };

  return (
    <div className="auth-page">
      <div className="auth-card">
        <img src="/logo.png" alt="" className="auth-logo" width="64" height="64" />
        <h1 className="auth-title">Log in</h1>
        {location.state?.expired && <Alert kind="info">Your session ended. Please log in again.</Alert>}
        <Alert>{error}</Alert>
        <form onSubmit={handleSubmit} noValidate={false}>
          <div className="form-group">
            <label className="label" htmlFor="email">Email</label>
            <input id="email" type="email" className="input" autoComplete="email" maxLength={254}
              value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} required />
          </div>
          <div className="form-group">
            <label className="label" htmlFor="password">Password</label>
            <input id="password" type="password" className="input" autoComplete="current-password" maxLength={72}
              value={form.password} onChange={(e) => setForm({ ...form, password: e.target.value })} required />
          </div>
          <button type="submit" className="btn btn-primary btn-block" disabled={loading}>
            {loading ? 'Logging in…' : 'Log in'}
          </button>
        </form>
        {DEMO_ENABLED && (
          <section className="demo-box" aria-labelledby="demo-title">
            <h2 id="demo-title">Try the demo</h2>
            <p>One click logs you in to a sample account. Demo data resets when the server restarts.</p>
            <div className="demo-grid">
              {DEMO_ACCOUNTS.map((a) => (
                <button key={a.email} type="button" className="demo-btn" disabled={loading}
                  onClick={() => signIn({ email: a.email, password: DEMO_PASSWORD })}>
                  <strong>Log in as {a.role.toLowerCase()}</strong>
                  <span>{a.name}</span>
                  <span>{a.hint}</span>
                </button>
              ))}
            </div>
          </section>
        )}
        <p className="auth-footer">New here? <Link to="/register">Create an account</Link></p>
      </div>
    </div>
  );
}
