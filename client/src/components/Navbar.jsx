import { Link, NavLink, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { Logo } from './Logo';

export function Navbar() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();

  const handleLogout = async () => {
    await logout();
    navigate('/');
  };

  return (
    <header className="navbar">
      <div className="container navbar-inner">
        <Link to="/" className="brand" aria-label="Doctor Pointera home">
          <Logo /> <span>Doctor Pointera</span>
        </Link>
        <nav className="nav-links" aria-label="Main">
          <NavLink to="/doctors" className="nav-link">Find a doctor</NavLink>
          {user?.role !== 'DOCTOR' && <NavLink to="/assistant" className="nav-link">Ask the assistant</NavLink>}
          {user?.role === 'PATIENT' && (
            <NavLink to="/patient/appointments" className="nav-link">My appointments</NavLink>
          )}
          {user?.role === 'DOCTOR' && (
            <>
              <NavLink to="/doctor/schedule" className="nav-link">Schedule</NavLink>
              <NavLink to="/doctor/profile" className="nav-link">Profile & hours</NavLink>
            </>
          )}
          {user ? (
            <div className="nav-user">
              <span className="nav-name" title={user.email}>
                {user.role === 'DOCTOR' ? 'Dr. ' : ''}{user.fullName}
              </span>
              <button onClick={handleLogout} className="btn btn-ghost btn-sm">Log out</button>
            </div>
          ) : (
            <div className="nav-user">
              <Link to="/login" className="btn btn-ghost btn-sm">Log in</Link>
              <Link to="/register" className="btn btn-primary btn-sm">Create account</Link>
            </div>
          )}
        </nav>
      </div>
    </header>
  );
}
