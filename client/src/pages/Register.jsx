import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { errorMessage } from '../api/axios';
import { Alert } from '../components/Alert';

const PASSWORD_RULE = /^(?=.*[A-Za-z])(?=.*\d).{8,72}$/;

export default function Register() {
  const { register } = useAuth();
  const navigate = useNavigate();
  const [form, setForm] = useState({ fullName: '', email: '', phone: '', password: '', role: 'PATIENT' });
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    if (!PASSWORD_RULE.test(form.password)) {
      setError('Password needs 8 to 72 characters with at least one letter and one digit.');
      return;
    }
    setLoading(true);
    try {
      const user = await register({ ...form, phone: form.phone || null });
      navigate(user.role === 'DOCTOR' ? '/doctor/profile' : '/doctors', { replace: true });
    } catch (err) {
      setError(errorMessage(err, 'Registration failed'));
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="auth-page">
      <div className="auth-card">
        <h1 className="auth-title">Create your account</h1>
        <Alert>{error}</Alert>
        <form onSubmit={handleSubmit}>
          <fieldset className="role-picker">
            <legend className="label">I am a</legend>
            {[['PATIENT', 'Patient', 'Book and follow appointments'], ['DOCTOR', 'Doctor', 'Publish my hours and manage visits']]
              .map(([value, title, hint]) => (
                <label key={value} className={`role-option ${form.role === value ? 'active' : ''}`}>
                  <input type="radio" name="role" value={value} checked={form.role === value} onChange={set('role')} />
                  <strong>{title}</strong>
                  <span>{hint}</span>
                </label>
              ))}
          </fieldset>
          <div className="form-group">
            <label className="label" htmlFor="fullName">Full name</label>
            <input id="fullName" className="input" autoComplete="name" minLength={2} maxLength={100}
              value={form.fullName} onChange={set('fullName')} required />
          </div>
          <div className="form-group">
            <label className="label" htmlFor="email">Email</label>
            <input id="email" type="email" className="input" autoComplete="email" maxLength={254}
              value={form.email} onChange={set('email')} required />
          </div>
          <div className="form-group">
            <label className="label" htmlFor="phone">Phone <span className="optional">(optional)</span></label>
            <input id="phone" type="tel" className="input" autoComplete="tel" maxLength={30}
              value={form.phone} onChange={set('phone')} />
          </div>
          <div className="form-group">
            <label className="label" htmlFor="password">Password</label>
            <input id="password" type="password" className="input" autoComplete="new-password" minLength={8} maxLength={72}
              value={form.password} onChange={set('password')} required aria-describedby="pw-hint" />
            <p id="pw-hint" className="hint">At least 8 characters, with a letter and a digit.</p>
          </div>
          <button type="submit" className="btn btn-primary btn-block" disabled={loading}>
            {loading ? 'Creating account…' : 'Create account'}
          </button>
        </form>
        <p className="auth-footer">Already registered? <Link to="/login">Log in</Link></p>
      </div>
    </div>
  );
}
