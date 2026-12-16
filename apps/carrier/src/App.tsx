import { Navigate, Route, Routes } from "react-router-dom";
import { AuthLayout } from "./components/AuthLayout";
import { GuestOnly, RequireCarrier } from "./components/guards";
import ForgotPassword from "./pages/ForgotPassword";
import Loads from "./pages/Loads";
import Login from "./pages/Login";
import NotFound from "./pages/NotFound";
import Profile from "./pages/Profile";
import Register from "./pages/Register";
import ResetPassword from "./pages/ResetPassword";
import TripEditor from "./pages/TripEditor";
import Trips from "./pages/Trips";
import VerifyEmail from "./pages/VerifyEmail";

/**
 * /verify-email and /reset-password are the paths the API puts in carrier emails
 * (app.carrier-frontend-url + path): keep them in step with VerificationEmailSender,
 * VerificationReminderService and ForgotPasswordService.
 */
export function AppRoutes() {
  return (
    <Routes>
      <Route path="/" element={<Navigate to="/trips" replace />} />

      <Route element={<AuthLayout />}>
        <Route element={<GuestOnly />}>
          <Route path="/login" element={<Login />} />
          <Route path="/register" element={<Register />} />
        </Route>
        <Route path="/verify-email" element={<VerifyEmail />} />
        <Route path="/forgot-password" element={<ForgotPassword />} />
        <Route path="/reset-password" element={<ResetPassword />} />
      </Route>

      <Route element={<RequireCarrier />}>
        {/* The editor is a panel over the list, so it is a child of /trips. */}
        <Route path="/trips" element={<Trips />}>
          <Route path="new" element={<TripEditor />} />
          <Route path=":id" element={<TripEditor />} />
        </Route>
        <Route path="/loads" element={<Loads />} />
        <Route path="/profile" element={<Profile />} />
      </Route>

      <Route path="*" element={<NotFound />} />
    </Routes>
  );
}
