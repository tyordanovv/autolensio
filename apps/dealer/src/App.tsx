import { Toaster } from "@/components/ui/toaster";
import { Toaster as Sonner } from "@/components/ui/sonner";
import { TooltipProvider } from "@/components/ui/tooltip";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { BrowserRouter, Routes, Route, Navigate } from "react-router-dom";
import { AuthProvider, SessionExpiredError } from "@/contexts/AuthContext";
import { ThemeProvider } from "@/contexts/ThemeContext";
import ProtectedRoute from "@/components/ProtectedRoute";
import Dashboard from "./pages/Dashboard";
import Analytics from "./pages/Analytics";
import AnalyticsDetail from "./pages/AnalyticsDetail";
import Login from "./pages/Login";
import ForgotPassword from "./pages/ForgotPassword";
import ResetPassword from "./pages/ResetPassword";
import VerifyEmail from "./pages/VerifyEmail";
import EmailPreferences from "./pages/EmailPreferences";
import Terms from "./pages/Terms";
import Privacy from "./pages/Privacy";
import Details from "./pages/Details";
import Profile from "./pages/Profile";
import SavedConfigs from "./pages/SavedConfigs";
import MarketSignals from "./pages/MarketSignals";
import Garage from "./pages/Garage";
import Transport from "./pages/Transport";
import TransportTrips from "./pages/TransportTrips";
import NotFound from "./pages/NotFound";

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      // An expired session won't recover by retrying — the user is being sent to /login
      retry: (failureCount, error) => !(error instanceof SessionExpiredError) && failureCount < 3,
    },
    mutations: {
      retry: false,
    },
  },
});

const App = () => (
  <ThemeProvider>
  <QueryClientProvider client={queryClient}>
    <TooltipProvider>
      <AuthProvider>
        <Toaster />
        <Sonner />
        <BrowserRouter>
          <Routes>
            <Route path="/login" element={<Login />} />
            {/* Direct registration entry point, linked from the marketing site */}
            <Route path="/register" element={<Login initialRegister />} />
            <Route path="/forgot-password" element={<ForgotPassword />} />
            <Route path="/reset-password" element={<ResetPassword />} />
            <Route path="/verify-email" element={<VerifyEmail />} />
            {/* Reached via the unsubscribe link in campaign emails — no login required */}
            <Route path="/email-preferences" element={<EmailPreferences />} />
            {/* Legal documents stay public — they must be readable before an account exists */}
            <Route path="/terms" element={<Terms />} />
            <Route path="/privacy" element={<Privacy />} />
            <Route
              path="/"
              element={
                <ProtectedRoute>
                  <Dashboard />
                </ProtectedRoute>
              }
            />
            <Route
              path="/analytics"
              element={
                <ProtectedRoute>
                  <Analytics />
                </ProtectedRoute>
              }
            />
            <Route
              path="/analytics/:make/:model/:generation"
              element={
                <ProtectedRoute>
                  <AnalyticsDetail />
                </ProtectedRoute>
              }
            />
            <Route
              path="/details/:id"
              element={
                <ProtectedRoute>
                  <Details />
                </ProtectedRoute>
              }
            />
            <Route
              path="/profile"
              element={
                <ProtectedRoute>
                  <Profile />
                </ProtectedRoute>
              }
            />
            <Route
              path="/saved-configs"
              element={
                <ProtectedRoute>
                  <SavedConfigs />
                </ProtectedRoute>
              }
            />
            <Route
              path="/garage"
              element={
                <ProtectedRoute>
                  <Garage />
                </ProtectedRoute>
              }
            />
            <Route
              path="/transport"
              element={
                <ProtectedRoute>
                  <Transport />
                </ProtectedRoute>
              }
            />
            <Route
              path="/transport/trips"
              element={
                <ProtectedRoute>
                  <TransportTrips />
                </ProtectedRoute>
              }
            />
            <Route
              path="/market-signals"
              element={
                <ProtectedRoute>
                  <MarketSignals />
                </ProtectedRoute>
              }
            />
            {/* Monthly campaign emails sent before the fix linked here; the dashboard lives at "/". */}
            <Route path="/dashboard" element={<Navigate to="/" replace />} />
            <Route path="*" element={<NotFound />} />
          </Routes>
        </BrowserRouter>
      </AuthProvider>
    </TooltipProvider>
  </QueryClientProvider>
  </ThemeProvider>
);

export default App;
