import { useEffect, useState } from "react";

// ---------- Breathing exercises ----------

// Each step: what to do and for how many seconds. "scale" = how big the circle is at the end of the step.
const EXERCISES = {
  box: {
    name: "Box breathing",
    about: "Breathe in, hold, out, hold, 4 seconds each. Steadies you when you feel tense.",
    steps: [
      { label: "Breathe in", seconds: 4, scale: 1 },
      { label: "Hold", seconds: 4, scale: 1 },
      { label: "Breathe out", seconds: 4, scale: 0.55 },
      { label: "Hold", seconds: 4, scale: 0.55 },
    ],
  },
  calm: {
    name: "Calm breathing",
    about: "In for 4, out for 6. A longer breath out helps your body slow down.",
    steps: [
      { label: "Breathe in", seconds: 4, scale: 1 },
      { label: "Breathe out", seconds: 6, scale: 0.55 },
    ],
  },
  sleep: {
    name: "4-7-8 breathing",
    about: "In for 4, hold for 7, out for 8. Often used to wind down before sleep.",
    steps: [
      { label: "Breathe in", seconds: 4, scale: 1 },
      { label: "Hold", seconds: 7, scale: 1 },
      { label: "Breathe out", seconds: 8, scale: 0.55 },
    ],
  },
};

function BreathingExercise() {
  const [kind, setKind] = useState("box");
  const [running, setRunning] = useState(false);
  // step = which part of the breath, left = seconds left in it, rounds = full breaths done
  const [t, setT] = useState({ step: 0, left: 0, rounds: 0 });
  const exercise = EXERCISES[kind];
  const current = exercise.steps[t.step];
  const { left, rounds } = t;

  useEffect(() => {
    if (!running) return undefined;
    const timer = setInterval(() => {
      setT((prev) => {
        if (prev.left > 1) return { ...prev, left: prev.left - 1 };
        const next = (prev.step + 1) % exercise.steps.length;
        return { step: next, left: exercise.steps[next].seconds, rounds: prev.rounds + (next === 0 ? 1 : 0) };
      });
    }, 1000);
    return () => clearInterval(timer);
  }, [running, exercise]);

  function start() {
    setT({ step: 0, left: exercise.steps[0].seconds, rounds: 0 });
    setRunning(true);
  }

  function stop() {
    setRunning(false);
    setT((prev) => ({ ...prev, step: 0 }));
  }

  function choose(k) {
    setRunning(false);
    setT({ step: 0, left: 0, rounds: 0 });
    setKind(k);
  }

  const scale = running ? current.scale : 0.55;
  const seconds = running ? current.seconds : 0;

  return (
    <section className="card stack" aria-labelledby="breathing-title">
      <h2 id="breathing-title">Breathing exercises</h2>
      <div className="segmented breathing-choice" role="radiogroup" aria-label="Choose an exercise">
        {Object.entries(EXERCISES).map(([k, e]) => (
          <button key={k} type="button" role="radio" aria-checked={kind === k}
            className={kind === k ? "active" : ""} onClick={() => choose(k)}>
            {e.name}
          </button>
        ))}
      </div>
      <p className="muted">{exercise.about}</p>

      <div className="breathing">
        <div className="breath-circle" aria-hidden="true"
          style={{ transform: `scale(${scale})`, transitionDuration: `${seconds}s` }} />
        <div className="breath-text" role="status" aria-live="polite">
          {running ? (
            <>
              <strong>{current.label}</strong>
              <span className="breath-count">{left}</span>
            </>
          ) : (
            <strong>Press Start</strong>
          )}
        </div>
      </div>

      <div className="row align-center">
        {running ? (
          <button type="button" className="button outline" onClick={stop}>Stop</button>
        ) : (
          <button type="button" className="button primary" onClick={start}>Start</button>
        )}
        {rounds > 0 && <span className="muted">{rounds} {rounds === 1 ? "round" : "rounds"} done. Try 4 or 5.</span>}
      </div>
      <p className="muted small-text">Breathe gently through your nose if you can. If you feel dizzy, stop and breathe normally.</p>
    </section>
  );
}

// ---------- Grounding ----------

const GROUNDING = [
  { n: 5, text: "things you can see" },
  { n: 4, text: "things you can touch" },
  { n: 3, text: "things you can hear" },
  { n: 2, text: "things you can smell" },
  { n: 1, text: "thing you can taste" },
];

function Grounding() {
  const [done, setDone] = useState([]);
  const toggle = (i) => setDone((d) => (d.includes(i) ? d.filter((x) => x !== i) : [...d, i]));
  return (
    <section className="card stack" aria-labelledby="grounding-title">
      <h2 id="grounding-title">5-4-3-2-1 grounding</h2>
      <p className="muted">When your thoughts are racing, bring yourself back to the present. Take your time with each one.</p>
      <ul className="grounding-list">
        {GROUNDING.map((g, i) => (
          <li key={g.n}>
            <label className={done.includes(i) ? "done" : ""}>
              <input type="checkbox" checked={done.includes(i)} onChange={() => toggle(i)} />
              <span className="grounding-n">{g.n}</span>
              <span>{g.text}</span>
            </label>
          </li>
        ))}
      </ul>
      {done.length === GROUNDING.length && (
        <p className="success-text" role="status">Nice work. Notice how you feel now, even if it's only a little different.</p>
      )}
    </section>
  );
}

// ---------- Quick resets ----------

const RESETS = [
  { title: "Move for 5 minutes", text: "A short walk, stretching or dancing to one song can shift your mood." },
  { title: "Write it down", text: "Put what's on your mind in your private journal. It often feels smaller on paper." },
  { title: "Reach out", text: "Text a friend or family member. You don't have to explain everything." },
  { title: "Look after the basics", text: "Water, something to eat, and a regular bedtime make hard days easier." },
  { title: "Break it into one step", text: "If everything feels like too much, pick the smallest next step and do only that." },
  { title: "Limit the scroll", text: "Put your phone away for 20 minutes, especially before bed." },
];

// ---------- Support groups and helplines ----------

const SUPPORT = [
  {
    name: "NYIT Counseling & Wellness",
    who: "NYIT students",
    text: "Free, confidential counseling and group counseling on campus.",
    contacts: [
      { label: "New York City: 212-261-1770", href: "tel:+12122611770" },
      { label: "Long Island: 516-686-7976", href: "tel:+15166867976" },
      { label: "counseling@nyit.edu", href: "mailto:counseling@nyit.edu" },
    ],
    link: "https://www.nyit.edu/student-life/counseling-and-wellness/",
  },
  {
    name: "NAMI support groups",
    who: "Adults 18+, and families",
    text: "Free, peer-led groups: NAMI Connection for people living with a mental health condition, and NAMI Family Support Group for loved ones.",
    contacts: [
      { label: "HelpLine: 800-950-6264", href: "tel:+18009506264" },
      { label: 'Text "helpline" to 62640', href: "sms:62640" },
    ],
    note: "HelpLine: Monday to Friday, 10 AM to 10 PM ET. Not a crisis line.",
    link: "https://nami.org/SupportGroups",
  },
  {
    name: "The Trevor Project",
    who: "LGBTQ+ young people",
    text: "Trained counselors by phone, text or chat, 24/7.",
    contacts: [
      { label: "Call 1-866-488-7386", href: "tel:+18664887386" },
      { label: "Text START to 678-678", href: "sms:678678" },
    ],
    link: "https://www.thetrevorproject.org/get-help/",
  },
  {
    name: "SAMHSA National Helpline",
    who: "Anyone, and their families",
    text: "Free, confidential referrals to local treatment, support groups and services for mental health or substance use, 24/7, in English and Spanish.",
    contacts: [
      { label: "Call 1-800-662-4357", href: "tel:+18006624357" },
      { label: "Text your ZIP code to 435748", href: "sms:435748" },
    ],
    link: "https://www.samhsa.gov/find-help/helplines/national-helpline",
  },
];

// Breathing exercises, grounding, quick coping ideas, and support groups and helplines
export default function ResourcesPage({ onCrisis }) {
  return (
    <main className="container page stack-lg resources-page">
      <div>
        <h1>Resources</h1>
        <p className="muted lead">Tools you can use right now, and people you can talk to.</p>
      </div>

      <div className="crisis-strip" role="note">
        <span>
          <strong>In crisis?</strong> Call or text <a href="tel:988">988</a>, text HOME to <a href="sms:741741">741741</a>,
          or call <a href="tel:911">911</a> if you're in danger.
        </span>
        <button type="button" className="button small crisis-solid" onClick={onCrisis}>Need help now?</button>
      </div>

      <div className="resources-grid">
        <BreathingExercise />
        <Grounding />
      </div>

      <section className="card stack" aria-labelledby="resets-title">
        <h2 id="resets-title">Quick resets</h2>
        <ul className="reset-grid">
          {RESETS.map((r) => (
            <li key={r.title}>
              <strong>{r.title}</strong>
              <span className="muted">{r.text}</span>
            </li>
          ))}
        </ul>
      </section>

      <section className="stack" aria-labelledby="support-title">
        <h2 id="support-title">Support groups and helplines</h2>
        <ul className="support-grid">
          {SUPPORT.map((s) => (
            <li key={s.name} className="card stack-sm">
              <div>
                <h3>{s.name}</h3>
                <span className="pill pill-scheduled">{s.who}</span>
              </div>
              <p>{s.text}</p>
              <ul className="contact-list">
                {s.contacts.map((c) => (
                  <li key={c.label}><a href={c.href}>{c.label}</a></li>
                ))}
              </ul>
              {s.note && <p className="muted small-text">{s.note}</p>}
              <a className="small-text" href={s.link} target="_blank" rel="noopener noreferrer">
                Visit website <span className="sr-only">(opens in a new tab)</span>
              </a>
            </li>
          ))}
        </ul>
        <p className="muted small-text">
          Phone numbers checked December 2026. MindCare isn't connected to these organizations.
        </p>
      </section>
    </main>
  );
}
