import { Routes, Route, Navigate, Outlet } from 'react-router-dom';
import { AuthProvider, ProtectedRoute, useAuth, homeFor } from './context/AuthContext';
import { Navbar } from './components/Navbar';
import Login from './pages/Login';
import Register from './pages/Register';
import Home from './pages/Home';
import DoctorSearch from './pages/DoctorSearch';
import PatientDashboard from './pages/PatientDashboard';
import DoctorDashboard from './pages/DoctorDashboard';
import ProfileSetup from './pages/ProfileSetup';
import AssistantBooking from './pages/AssistantBooking';

function Layout() {
  return (
    <div className="shell">
      <a href="#main" className="skip-link">Skip to content</a>
      <Navbar />
      <main id="main" className="main">
        <Outlet />
      </main>
      <footer className="footer">
        <div className="container">Doctor Pointera, a client/server application built with React and Spring Boot.</div>
      </footer>
    </div>
  );
}

function AppRoutes() {
  const { user, loading } = useAuth();
  if (loading) return <div className="loading" role="status">Loading…</div>;

  return (
    <Routes>
      <Route element={<Layout />}>
        <Route path="/" element={<Home />} />
        <Route path="/login" element={user ? <Navigate to={homeFor(user)} replace /> : <Login />} />
        <Route path="/register" element={user ? <Navigate to={homeFor(user)} replace /> : <Register />} />
        <Route path="/doctors" element={<DoctorSearch />} />
        <Route path="/assistant" element={<AssistantBooking />} />

        <Route element={<ProtectedRoute roles={['PATIENT']}><Outlet /></ProtectedRoute>}>
          <Route path="/patient/appointments" element={<PatientDashboard />} />
        </Route>

        <Route element={<ProtectedRoute roles={['DOCTOR']}><Outlet /></ProtectedRoute>}>
          <Route path="/doctor/schedule" element={<DoctorDashboard />} />
          <Route path="/doctor/profile" element={<ProfileSetup />} />
        </Route>
      </Route>
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}

export default function App() {
  return (
    <AuthProvider>
      <AppRoutes />
    </AuthProvider>
  );
}
