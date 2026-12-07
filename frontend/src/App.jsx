import { useCallback, useEffect, useRef, useState } from "react";
import { getMe, logout } from "./api.js";
import AdminDashboard from "./components/AdminDashboard.jsx";
import AuthLayout from "./components/AuthLayout.jsx";
import ChatbotWidget from "./components/ChatbotWidget.jsx";
import CrisisModal from "./components/CrisisModal.jsx";
import Footer from "./components/Footer.jsx";
import Header from "./components/Header.jsx";
import LandingPage from "./components/LandingPage.jsx";
import LoginPage from "./components/LoginPage.jsx";
import PatientHome from "./components/PatientHome.jsx";
import RecoveryCode from "./components/RecoveryCode.jsx";
import ResourcesPage from "./components/ResourcesPage.jsx";
import RegisterPage from "./components/RegisterPage.jsx";
import TherapistDashboard from "./components/TherapistDashboard.jsx";

export default function App() {
  // undefined = still checking, null = signed out, object = signed in
  const [user, setUser] = useState(undefined);
  const [authView, setAuthView] = useState("landing"); // "landing" | "login" | "register" | "anonymous"
  const [recovery, setRecovery] = useState(null); // shown once after starting anonymously
  const [crisisOpen, setCrisisOpen] = useState(false);
  const [page, setPage] = useState("dashboard"); // signed in: "home" | "dashboard" | "resources"

  const [notice, setNotice] = useState(""); // e.g. "Your session ended"
  const userRef = useRef(user);
  useEffect(() => {
    userRef.current = user;
  }, [user]);

  // api.js fires this when the server says we're no longer signed in
  useEffect(() => {
    const onSessionEnded = () => {
      if (!userRef.current) return; // already signed out
      setUser(null);
      setRecovery(null);
      setNotice("Your session ended. Please sign in again.");
      setAuthView("login");
      setPage("dashboard");
    };
    window.addEventListener("mindcare:session-ended", onSessionEnded);
    return () => window.removeEventListener("mindcare:session-ended", onSessionEnded);
  }, []);

  // Who's signed in? The backend can take a few seconds to wake up (Cloud Run scales to zero when
  // nobody is using it), so after 1.5 s we show the public home page instead of a blank "Loading...",
  // and keep checking in the background. Nobody has to refresh the page.
  const [slowStart, setSlowStart] = useState(false); // still waiting after 1.5 s
  const [connecting, setConnecting] = useState(true); // the server hasn't answered yet
  useEffect(() => {
    let cancelled = false;
    let retryTimer;
    const slowTimer = setTimeout(() => setSlowStart(true), 1500);

    const check = (attempt) => {
      getMe()
        .then((u) => {
          if (cancelled) return;
          setConnecting(false);
          // Don't undo a sign-in the person finished while we were waiting
          setUser((current) => (current ? current : u));
        })
        .catch(() => {
          if (cancelled) return;
          setUser((current) => (current === undefined ? null : current)); // show the public page
          if (attempt < 6) {
            retryTimer = setTimeout(() => check(attempt + 1), 5000);
          } else {
            setConnecting(false);
          }
        });
    };
    check(1);

    return () => {
      cancelled = true;
      clearTimeout(slowTimer);
      clearTimeout(retryTimer);
    };
  }, []);

  async function handleLogout() {
    try {
      await logout();
    } finally {
      setUser(null);
      setAuthView("landing");
      setPage("dashboard");
    }
  }

  const signedIn = (u) => {
    setUser(u);
    setNotice("");
    setPage("dashboard");
  };

  const openCrisis = () => setCrisisOpen(true);
  const closeCrisis = useCallback(() => setCrisisOpen(false), []);
  const crisis = crisisOpen && <CrisisModal user={user} onClose={closeCrisis} />;

  if (user === undefined && !slowStart) {
    return <p className="loading">Loading...</p>;
  }

  // Signed out: the public home page comes first
  if (!user && !recovery && authView === "landing") {
    return (
      <>
        <LandingPage
          connecting={connecting && !user}
          onLogin={() => setAuthView("login")}
          onRegister={() => setAuthView("register")}
          onAnonymous={() => setAuthView("anonymous")}
          onCrisis={openCrisis}
        />
        {crisis}
      </>
    );
  }

  if (!user || recovery) {
    return (
      <>
        <AuthLayout onCrisis={openCrisis} onBack={recovery ? null : () => {
          setNotice("");
          setAuthView("landing");
        }}>
          {recovery ? (
            <RecoveryCode
              username={recovery.username}
              code={recovery.recoveryCode}
              onDone={() => {
                signedIn(recovery.user);
                setRecovery(null);
              }}
            />
          ) : authView === "login" || authView === "anonymous" ? (
            <LoginPage
              key={authView}
              startAnonymous={authView === "anonymous"}
              notice={notice}
              onLoggedIn={signedIn}
              onAnonymousStarted={setRecovery}
              onShowRegister={() => setAuthView("register")}
            />
          ) : (
            <RegisterPage onLoggedIn={signedIn} onShowLogin={() => setAuthView("login")} />
          )}
        </AuthLayout>
        {crisis}
      </>
    );
  }

  // The AI assistant (bottom-right) is for patients, on every signed-in page
  const isPatient = user.role === "Client" || user.role === "Anonymous";
  const chatbot = isPatient && <ChatbotWidget key={user.id} onCrisis={openCrisis} />;

  // Signed in, viewing the public home page
  if (page === "home") {
    return (
      <>
        <LandingPage
          user={user}
          onDashboard={() => setPage("dashboard")}
          onLogout={handleLogout}
          onCrisis={openCrisis}
        />
        {chatbot}
        {crisis}
      </>
    );
  }

  return (
    <>
      <Header user={user} page={page} onNavigate={setPage} onCrisis={openCrisis} onLogout={handleLogout} />
      {page === "resources" ? (
        <ResourcesPage onCrisis={openCrisis} />
      ) : user.role === "Admin" ? (
        <AdminDashboard user={user} />
      ) : user.role === "Therapist" ? (
        <TherapistDashboard user={user} />
      ) : (
        <PatientHome user={user} onCrisis={openCrisis} onOpenResources={() => setPage("resources")} />
      )}
      <Footer />
      {chatbot}
      {crisis}
    </>
  );
}
