# MindCare: Mental Health Support Web App

**CSCI-380 project by The Ventilators**

MindCare connects students with licensed therapists and gives them daily tools to look after their mental health: a mood check-in, a private journal, session booking, messages with their therapist, an AI wellness assistant, and one-tap crisis help.

> **In crisis?** Call or text **988** (Suicide & Crisis Lifeline, US) or call **911**.

---

## Start here

| I want to… | Go to |
|---|---|
| Understand the idea behind the project | [1. The idea](#1-the-idea) |
| See what the app can do | [2. What MindCare does](#2-what-mindcare-does) |
| Compare the proposal with what we built | [3. Proposal vs. what we built](#3-proposal-vs-what-we-built) |
| Try it or run it on my computer | [6. Try it and run it](#6-try-it-and-run-it) |
| Understand how the pieces connect | [5. How it fits together](#5-how-it-fits-together) |
| Make a change and get it merged | [10. Working on the code](#10-working-on-the-code) and [CONTRIBUTING.md](CONTRIBUTING.md) |
| Look up an endpoint or setting | [15. Reference](#15-reference) |

---

## 1. The idea

**The problem.** Many people, including students on our campus, struggle to stay consistent with their mental health care. Getting professional help is hard, and most apps only cover part of what people need.

**What already exists.**

| App | Good at | Missing |
|---|---|---|
| Talkspace [1] | Therapy with licensed therapists | Interactive journaling, progress dashboard |
| Daylio [2] | Journaling and mood tracking | Live sessions with a therapist |
| BetterHelp [3] | Different kinds of therapy (individual, couples, children), messaging, video sessions | — |

**Our idea.** One web app that puts it all together: therapists *and* daily self-care tools, with patients' data kept private and encrypted. Because it's a website, it works on any device or operating system.

**How we worked.** A hybrid of the **Spiral** and **Prototype** models: build a working version of each feature, check it (especially for privacy and safety risks), then improve it in the next round. We ranked features with **MoSCoW** (see section 3).

---

## 2. What MindCare does

✅ = built and live 🔜 = planned next

### Patients
- ✅ **Mood check-in** (1–5) once a day
- ✅ **Private journal**: entries are encrypted before they're saved. If an entry sounds like the person may be in danger, our crisis check shows them 988 and other support right away and alerts their therapist and the admins (who are told an entry was flagged, never what it says)
- ✅ **Book and cancel sessions** with verified therapists (30 or 50 minutes), choosing from the therapist's open times for the next two weeks
- ✅ **Messages** with their therapist (the therapist writes first)
- ✅ **MindCare Assistant**: an AI chat in the bottom-right corner, with crisis checks in front of it
- ✅ **"Need help now?"** on every page: 988 (call, text, chat), text HOME to 741741, 911, and "Let my therapist know"
- ✅ **Resources page**: guided breathing exercises (box, calm and 4-7-8 breathing), 5-4-3-2-1 grounding, quick coping ideas, and support groups and helplines (NYIT Counseling & Wellness, NAMI support groups, The Trevor Project, SAMHSA)
- ✅ **Video call** with their therapist for a booked session (from 10 minutes before it starts), with camera on/off; audio only if there's no camera
- 🔜 **Mood trend chart** on the dashboard

### Anonymous users
- ✅ "Continue anonymously" with an optional nickname; therapists only ever see the nickname
- ✅ A one-time username and recovery code to come back later
- ✅ Everything a patient can do

### Therapists
- ✅ Dashboard with their schedule
- ✅ **Available hours**: set their weekly hours (with breaks); patients can only book inside them
- ✅ **Crisis alerts** from their own patients (from "Need help now" or a flagged journal entry), marked as followed up when handled
- ✅ **Clinical notes**: one note per session; the patient's whole care team (every therapist with a session with them) can read them. Patients can't
- ✅ Messages to their patients
- ✅ **Video call** with a patient for a booked session
- ✅ Must be verified by an admin before patients can book them

### Admin
- ✅ **Report**: accounts, sessions, crisis alerts, AI chat use and new accounts per week (counts only), printable
- ✅ **Verify therapists** (or remove verification); patients can only book verified therapists
- ✅ **Suspend and restore accounts**: a suspended person is signed out everywhere and can't sign in
- ✅ **Crisis alerts**: every open alert, including patients with no therapist yet, with "Mark as followed up"
- ✅ **Clinical notes**: admins can read therapists' notes; each time asks for a reason and goes in the activity log
- ✅ **Activity log**: every admin action is recorded (who, what, when, why)
- Admins never see journals, messages or chats

---

## 3. Proposal vs. what we built

### MoSCoW priorities

| Priority | Feature | Status |
|---|---|---|
| **Must have** | Therapist access | ✅ Therapist accounts, booking, schedule, messages |
| | Crisis support | ✅ "Need help now?" screen, therapist alerts, crisis checks in the AI chat |
| | Dashboard (mood trends) | 🔜 Mood check-ins are saved; the trend chart is next |
| **Should have** | Mood check-in | ✅ |
| | Resource library | ✅ Resources page: breathing exercises, grounding, coping ideas, support groups and helplines |
| | Screening questionnaires | Not started |
| **Could have** | Community events | Not started |
| | Moderated peer support | Not started |
| | AI support companion (non-diagnostic) | ✅ MindCare Assistant (never diagnoses) |
| **Won't have** | Medication purchasing | Not built, as planned |
| | Video calls | Built after all, as an extra: encrypted **video calls** in the browser (WebRTC) |
| | Medical diagnosis | Not built, as planned; the AI is told never to diagnose |

### Who can do what

| Feature | Patient | Therapist | Admin | Status |
|---|---|---|---|---|
| Account management | ✅ | ✅ | ✅ | ✅ Sign-up and login; admin sign-in |
| Daily journaling (encrypted) | ✅ | — | — | ✅ |
| Mood and progress dashboard | ✅ own | ✅ assigned patients | — | 🔜 Check-ins saved; charts next |
| Therapy scheduling | ✅ book | ✅ set hours, see schedule | — | ✅ |
| Live sessions in the browser | ✅ | ✅ | — | ✅ Encrypted video call (WebRTC), audio-only fallback |
| Community discussion threads | ✅ | ✅ | ✅ moderate | Not started |
| Therapist session notes | — | ✅ care team | ✅ read, logged | ✅ Encrypted, one note per session |
| User and system administration | — | — | ✅ | ✅ Verify therapists, suspend accounts, activity log, report |

### What changed from the proposal

| Proposal said | What we did |
|---|---|
| MySQL on a local database, backed up by AWS | MySQL on **Google Cloud SQL**, backend on **Google Cloud Run**, frontend on **Vercel** |
| Three kinds of users | Added a fourth: **anonymous** users |
| Encrypted journals | Journals, therapist messages and AI chats are all encrypted (AES-256-GCM) |
| WebRTC video sessions | WebRTC video calls, encrypted, browser to browser (built, even though the MoSCoW table said "won't have") |
| AI companion as a "could have" | Built, with layered crisis detection |
| Built in IntelliJ IDEA | Any editor works; builds and tests also run automatically on GitHub |

---

## 4. Tools and technologies

| Area | Tools |
|---|---|
| **Frontend** | React 19, Vite 8, HTML and CSS (works on desktop and phone) |
| **Backend** | Java 21, Spring Boot 4.1 (Spring Web MVC, Spring Data JPA / Hibernate 7, Spring Security 7, Spring Session JDBC), Maven |
| **Database** | MySQL 8 (Google Cloud SQL live; Docker locally); H2 in-memory database for tests |
| **AI** | Google Gemini API |
| **Security** | BCrypt for passwords; AES-256-GCM for journals, messages and AI chats |
| **Hosting** | Vercel (frontend), Google Cloud Run (backend, `us-east4`), Google Cloud SQL (`mindcare-db`) |
| **Secrets** | Google Secret Manager and Vercel environment variables (never in GitHub) |
| **Containers** | Docker and Docker Compose |
| **CI/CD** | GitHub Actions |
| **Testing** | JUnit 5 and Spring Boot Test, Playwright (browser checks) |
| **Teamwork** | Git and GitHub (fork + pull request workflow), `gcloud` CLI |

---

## 5. How it fits together

```
 Browser  ──►  React app on Vercel
                  │  every /api/... request is forwarded to the backend
                  ▼
              Spring Boot API on Google Cloud Run  ──►  Google Gemini (AI assistant only)
                  │  reads secrets from Google Secret Manager
                  ▼
              MySQL database on Google Cloud SQL
```

In plain words:
1. You open the website (served by **Vercel**).
2. When the page needs data (log in, save a journal entry…), it calls `/api/...`. Vercel passes that on to our **Spring Boot** server on **Cloud Run** (see `frontend/vercel.json`).
3. The server checks who you are, applies the rules (for example "patients can only see their own journal"), and reads or writes the **MySQL** database on **Cloud SQL**.
4. For the AI assistant only, the server also asks **Google Gemini** for a reply.

Login sessions are stored in the database, so you stay signed in even when the server restarts.

---

## 6. Try it and run it

### Demo accounts

Created automatically when `SEED_DEMO_DATA=true` (the default):

| Username | Role |
|---|---|
| `jordan` | Patient |
| `dr.rivera`, `dr.okafor`, `dr.chen` | Verified therapists |
| `admin` | Admin (only on your own computer; the live admin is set up separately, see [Deploying](#deploying)) |

On your own computer the password is `Demo1234!`. On the live site the password is different and is shared privately with the team (it's in Secret Manager, never in GitHub).

### Run it on your computer

#### Option 1: Docker (easiest, no Java or Node needed)

Install [Docker Desktop](https://www.docker.com/products/docker-desktop/), then from the project folder (this starts MySQL, the backend and the frontend):

```
docker compose up --build
```

- App: http://localhost:3000
- API: http://localhost:8080/api/resources

Stop it with `Ctrl + C`.

#### Option 2: Run locally (for development)

You need **JDK 21 or newer**, **Node.js 20.19 or newer**, and a **MySQL** database.

**Start MySQL** (easiest with Docker):
```
docker compose up -d mysql
```
This also creates all the tables from `database/schema.sql`.

No Docker? Install MySQL Server locally with user `root` / password `root`, run `database/schema.sql` once (for example in MySQL Workbench), or point the backend at another database with the `DB_URL`, `DB_USERNAME` and `DB_PASSWORD` environment variables.

**Terminal 1: backend**
```
.\mvnw.cmd spring-boot:run        # Windows
./mvnw spring-boot:run            # Mac / Linux
```

**Terminal 2: frontend**
```
cd frontend
npm install
npm run dev
```

Open http://localhost:5173. Vite forwards `/api` requests to the backend, so both must be running.

> **Windows tip:** if you see `release version 21 not supported` or `UnsupportedClassVersionError`, your `JAVA_HOME` points to an old JDK. Point it at JDK 21+:
> ```
> setx JAVA_HOME "C:\path\to\your\jdk-21"
> ```
> then open a new terminal.

---

## 7. Project structure

```
mental_health_app/
├── src/main/java/com/mentalhealth/mentalhealth_backend/   ← backend (Spring Boot)
│   ├── controller/      the API endpoints (/api/...)
│   ├── service/         the rules: booking, accounts, crisis alerts, encryption, messages
│   ├── chatbot/         the AI assistant and its crisis detection
│   ├── model/           Java classes that match the database tables
│   ├── repository/      database queries
│   ├── dto/             what the API sends and receives
│   ├── security/        login, roles, rate limits
│   └── config/          demo accounts
├── src/test/            backend tests
├── frontend/            ← frontend (React)
│   ├── src/components/  one file per screen or widget (login, journal, booking, chat…)
│   ├── src/api.js       every call the frontend makes to the backend
│   └── vercel.json      forwards /api to the backend + security headers
├── database/
│   ├── schema.sql       all tables, for a brand-new database
│   └── migrations/      numbered changes for the live database + the script that runs them
├── docker-compose.yml   runs database + backend + frontend with one command
└── .github/workflows/   automatic tests and builds on GitHub
```

---

## 8. Security and privacy

Mental health data is sensitive, so privacy was a main goal from the proposal onward.

| What we protect | How |
|---|---|
| **Passwords** | Stored only as BCrypt hashes |
| **Journals, messages, AI chats, clinical notes** | Encrypted (AES-256-GCM) before they reach the database |
| **Who sees what** | Patients only see their own data; therapists only see their own patients (clinical notes: the patient's care team); anonymous users show only a nickname |
| **Crisis checks on journals** | Run on our own server; journal text is never sent to an AI service. Alerts say an entry was flagged, never what it says |
| **Admin access to notes** | Every time an admin opens a patient's clinical notes, it's written to the activity log with their reason |
| **Logins** | Secure session cookie (HttpOnly, SameSite=Strict, HTTPS-only when live), 8-hour timeout |
| **Guessing and spam** | 5 wrong passwords lock a username for 15 minutes; limits on new accounts, upcoming sessions (3) and AI messages (20 an hour) |
| **Secrets** | Kept in Google Secret Manager and Vercel, never in GitHub. The live server refuses to start without its encryption key and demo password |
| **The database** | The app never changes tables on its own (`ddl-auto=validate`); changes go through reviewed SQL files |
| **The website** | Security headers block framing and content sniffing |

Rate limits are counted per server, so keep Cloud Run at a few servers: `gcloud run services update mindcare-api --region us-east4 --max-instances=2 --project project-9a708d40-8549-4e26-b1e`.

---

## 9. How the main features work

### AI assistant

The round button in the bottom-right corner (patients and anonymous users) opens the **MindCare Assistant**. It is supportive, short, says it's an AI, and never diagnoses or gives medication advice.

**How a message is handled**

1. **Crisis check first.** Every message, and the last few together, is checked for crisis language (about 100 patterns, tested on 450+ real-world phrases). If found, the patient gets a fixed safety message (988, 741741, 911) and a 988 banner, and the message is **never** sent to the AI.
2. **Otherwise** the last 10 messages go to Google Gemini, with email addresses and phone numbers removed.
3. **Two backup checks.** If Gemini blocks a message for safety, or the AI marks its reply as a possible risk, it's treated as a crisis too. For 24 hours afterwards, the AI is told to keep checking on the person.

**Privacy**
- Chats are encrypted and deleted 30 days after the last message; patients can delete a chat any time.
- The chat window tells patients that replies come from Google's Gemini, that nobody monitors the chat, and not to type names or personal details.
- On Google's free tier, Google may use and read what's typed. Use made-up messages for demos, or a key from a Google project with billing turned on for real use.
- Without an AI key the assistant still works, with a fixed reply (crisis checks still run).

### Booking and available hours

- Each therapist sets **weekly available hours** on their dashboard, e.g. Monday 10–12 and 2–4, weekends off. Until they do, they can be booked any day from 9 AM to 9 PM.
- Hours are saved in `THERAPIST_PROFILE.availabilitySchedule` as readable text, e.g. `MONDAY=10:00-12:00,14:00-16:00;TUESDAY=09:00-17:00`.
- Patients pick a therapist and a length, then a **day and time from the open times**: inside the hours, in the future, on the quarter hour, and not overlapping another session of the therapist's or their own.
- The server checks all of this again when booking, so a time outside the hours can't be booked by any route.

### Video calls

Calls send the camera and microphone. People can turn their camera off (the other side then sees their initials), and anyone without a camera joins with audio only. A **Larger** button makes the call window big.

A **Join call** button appears on a booked session from 10 minutes before it starts until 30 minutes after it ends, for the patient and the therapist of that session only.

1. Each browser asks for the microphone, then tells our server it has joined.
2. The two browsers find each other through short messages they leave for each other on our server (`CALL_SIGNAL`, deleted after 2 minutes). The therapist's browser always starts the connection and the patient's answers.
3. The **audio goes directly between the two browsers (WebRTC), encrypted**. It never passes through our server and is never recorded.
4. If someone reloads the page or loses the connection, joining again reconnects both sides. Leaving tells the other person straight away.
5. `CALL_SESSION` and `CALL_PARTICIPANT` keep the call history: who joined, when, and whether it happened (`Ended`) or only one person came (`Missed`).

Calls between some networks (school or office Wi-Fi, some phone networks) can't connect directly and need a relay ("TURN") server, which passes the encrypted audio along without being able to hear it. We use Metered's free Open Relay (20 GB a month): `CALL_TURN_URL` (one or more `turn:`/`turns:` addresses, separated by commas), `CALL_TURN_USERNAME` and `CALL_TURN_CREDENTIAL`, all kept in Secret Manager.

### Clinical notes

- A therapist presses **Notes** on a session in their schedule (or picks a patient under **Clinical notes**) and writes the note for that session. Saving again updates it; only the author can edit.
- **Care team:** every therapist with a scheduled or completed session with the patient can read all of that patient's notes. A cancelled booking doesn't count.
- **Admins** can read notes from the admin dashboard. They give a reason, and each view goes into `ADMIN_ACTION_LOG` as "Read clinical notes".
- Notes live in `SESSION_NOTES` (one per appointment), encrypted like the journal. Patients never see them.

### Crisis checks on journal entries

1. When a patient saves a journal entry, the server runs the same crisis check the AI assistant uses (`CrisisDetector`, about 100 patterns) **before** encrypting it. Nothing is sent to Gemini.
2. On a match, the entry is marked (`JOURNAL_ENTRY.flaggedCrisis`) and a crisis alert is raised (`CLIENT_PROFILE.isCrisisActive`, with `crisisSource = "Journal"`).
3. **The patient** sees 988, text 988, 741741 and 911 right under the journal, and who was told.
4. **Their therapist(s)** see "wrote a journal entry that our crisis check flagged" in Crisis alerts, with Send follow-up.
5. **Admins** see every open alert, so patients with no therapist yet still get a follow-up.
6. Whoever follows up presses **Mark as followed up**; that clears it for everyone. Admin closes are logged.

### Admin

Admins sign in from **"Sign in as admin"** under the login form. Nobody can sign up as an admin:
- **Live site:** the admin account is created from `ADMIN_USERNAME` and `ADMIN_PASSWORD` in Secret Manager (see [Deploying](#deploying)).
- **Your computer:** the demo data also creates `admin` (password `Demo1234!`). It is never created on the live site.

What admins can do:
- **Report** with counts of accounts, sessions, open crisis alerts, AI chat use, voice calls and new accounts per week. **Print report** gives a clean printout.
- **Verify therapists** or remove verification. This fills in `THERAPIST_PROFILE.verifiedBy` and `verifiedAt`.
- **Suspend or restore accounts** (`USER.isActive`). Suspending signs the person out everywhere at once. Admins can't suspend themselves or other admins.
- **Crisis alerts**: every open alert (button or flagged journal entry) and which therapist can see it. Closing one is logged.
- **Clinical notes**: read a patient's notes after giving a reason; every view is logged.
- **Activity log**: every change, and every time notes are read, goes into `ADMIN_ACTION_LOG`, with an optional reason.

Admins never see journals, messages or AI chats: they stay encrypted and private.

---

## 10. Working on the code

### The everyday flow

1. Make a branch: `git checkout main && git pull && git checkout -b feature/my-change`
2. Make your change and run it locally ([section 6](#6-try-it-and-run-it)).
3. Push and open a pull request on GitHub.
4. GitHub runs the tests and builds automatically. **Only merge when it shows ✅.**
5. After merging, deploy the backend (below). Vercel updates the frontend automatically.

Full details for forks and pull requests: [CONTRIBUTING.md](CONTRIBUTING.md).

### What GitHub checks (CI/CD)

| When | What happens |
|---|---|
| A pull request is opened or updated | Backend tests run, the frontend is built, and both Docker images are built. The pull request shows ✅ or ❌ |
| Code is merged into `main` | The same checks, then Docker images are published to GitHub Container Registry |

### Changing the database

The tables are in [`database/schema.sql`](database/schema.sql). A change needs two things:
1. Update `schema.sql` (used for brand-new databases).
2. Add a numbered file in `database/migrations/` for the live database, and run it **before** deploying code that needs it:
   ```
   bash database/migrations/run-on-cloud-sql.sh database/migrations/004_notes_and_journal_alerts.sql
   ```
   You only need your `gcloud` login, no database password.

| Migration | Adds |
|---|---|
| `002_follow_up_messages.sql` | Therapist ↔ patient messages |
| `003_next_version.sql` | Tables for the AI assistant, voice calls and admin, plus account and therapist-verification columns. Safe to run again |
| `004_notes_and_journal_alerts.sql` | `SESSION_NOTES.updatedAt`, `JOURNAL_ENTRY.flaggedCrisis`, `CLIENT_PROFILE.crisisSource` and `crisisRaisedAt`. Safe to run again |

| Table group | Tables |
|---|---|
| Accounts | `USER`, `CLIENT_PROFILE`, `THERAPIST_PROFILE` |
| Care | `APPOINTMENT`, `JOURNAL_ENTRY`, `FOLLOW_UP_MESSAGE`, `SESSION_NOTES` |
| AI assistant | `CHATBOT_CONVERSATION`, `CHATBOT_MESSAGE` |
| Voice calls | `CALL_SESSION`, `CALL_PARTICIPANT`, `CALL_SIGNAL` |
| Admin | `ADMIN_ACTION_LOG` |

### Deploying

| Part | Where | How it's updated |
|---|---|---|
| Frontend | Vercel (root directory `frontend`) | Automatically on every merge to `main` |
| Backend | Google Cloud Run, service `mindcare-api`, region `us-east4` | `gcloud run deploy` (below) |
| Database | Google Cloud SQL, instance `mindcare-db`, database `mental_health_db` | Migration scripts (above) |
| Secrets | Google Secret Manager | `gcloud secrets ...` (never in GitHub) |

All `gcloud` commands use `--project project-9a708d40-8549-4e26-b1e`, so they work even if your default project is different.

Deploy the backend after merging to `main` (from the `mental_health_app` folder, on `main`, after `git pull`):
```
gcloud run deploy mindcare-api --source . --region us-east4 --project project-9a708d40-8549-4e26-b1e
```
Cloud Run keeps the existing environment variables and secrets between deploys.

Turning the AI assistant on (once): create a key at https://aistudio.google.com/apikey, then run these. The first line waits for you to paste the key and press Enter (nothing is shown while you paste).
```
read -rs GEMINI_KEY
printf '%s' "$GEMINI_KEY" | gcloud secrets create gemini-api-key --data-file=- --project project-9a708d40-8549-4e26-b1e; unset GEMINI_KEY
SA=$(gcloud run services describe mindcare-api --region us-east4 --project project-9a708d40-8549-4e26-b1e --format='value(spec.template.spec.serviceAccountName)')
SA=${SA:-$(gcloud projects describe project-9a708d40-8549-4e26-b1e --format='value(projectNumber)')-compute@developer.gserviceaccount.com}
gcloud secrets add-iam-policy-binding gemini-api-key --member="serviceAccount:$SA" --role=roles/secretmanager.secretAccessor --project project-9a708d40-8549-4e26-b1e
gcloud run deploy mindcare-api --source . --region us-east4 --project project-9a708d40-8549-4e26-b1e --update-secrets GEMINI_API_KEY=gemini-api-key:latest
```

Creating the live admin account (once): pick a username and a password of at least 12 characters, then run these. The first line waits for you to type the username and press Enter; the second waits for the password (nothing is shown while you type it).
```
read -r ADMIN_USER
read -rs ADMIN_PASS
printf '%s' "$ADMIN_USER" | gcloud secrets create admin-username --data-file=- --project project-9a708d40-8549-4e26-b1e
printf '%s' "$ADMIN_PASS" | gcloud secrets create admin-password --data-file=- --project project-9a708d40-8549-4e26-b1e
unset ADMIN_USER ADMIN_PASS
SA=$(gcloud run services describe mindcare-api --region us-east4 --project project-9a708d40-8549-4e26-b1e --format='value(spec.template.spec.serviceAccountName)')
SA=${SA:-$(gcloud projects describe project-9a708d40-8549-4e26-b1e --format='value(projectNumber)')-compute@developer.gserviceaccount.com}
for s in admin-username admin-password; do gcloud secrets add-iam-policy-binding $s --member="serviceAccount:$SA" --role=roles/secretmanager.secretAccessor --project project-9a708d40-8549-4e26-b1e; done
gcloud run deploy mindcare-api --source . --region us-east4 --project project-9a708d40-8549-4e26-b1e --update-secrets ADMIN_USERNAME=admin-username:latest,ADMIN_PASSWORD=admin-password:latest
```
The account is created the next time the server starts. Changing the secret later doesn't change an account that already exists.

---

## 11. Testing

| What | How |
|---|---|
| **Backend** (112 tests) | Run `./mvnw verify`. Covers sign-up and login, lockout, rate limits, booking rules, journal encryption, messages, the AI assistant (using a fake AI, so no real calls), admin rules (only admins, verification, suspending, the log) voice calls (who can join and when, signals, leaving, clean-up) and available hours (saving, checking, open times, booking inside the hours), clinical notes (care team only, encrypted, admin views logged) and journal crisis checks (flagging, alerts to therapist and admins, closing them) |
| **Crisis detection** | 450+ real-world phrases: 245 of 246 risk phrases caught; 2 of 206 everyday phrases flagged by mistake (a false alarm only shows support numbers) |
| **Frontend** | Built on every pull request. The chat window was checked in a real browser (Playwright) on desktop and phone sizes, including keyboard and screen-reader use |
| **Database** | `schema.sql` and the migrations were run on a real MySQL-compatible database before merging |

---

## 12. Timeline

**Planned in the proposal (6 weeks)**

| Weeks | Plan |
|---|---|
| 1–2 | Setup and core screens: login, dashboard, journal, admin portal (≈35 h) |
| 3–4 | Login for client, therapist and admin; encrypted journal; progress dashboard (≈40 h) |
| 5 | Video calls, appointment calendar (≈25 h) |
| 6 | Testing and bug fixes (≈10 h) |

**What we actually built, in order**

1. Spring Boot starter: home, resources, simple appointments
2. Docker, Git workflow and automatic GitHub checks
3. MySQL database and the login system (patient, therapist, anonymous)
4. Landing page, dashboard, mood check-in, encrypted journal, booking, crisis screen with therapist alerts
5. Going live: Cloud SQL, Cloud Run, Vercel, secrets in Secret Manager
6. Security hardening: lockouts, limits, required secrets, security headers
7. Therapist ↔ patient messages
8. Database tables for the next version (AI chat, voice calls, admin)
9. AI assistant with crisis detection
10. Admin login and voice calls
11. Therapists' available hours and booking from open times

---

## 13. Roadmap

- **Mood trend chart** on the patient dashboard (a "must have" from the proposal)
- Later: screening questionnaires, community discussion threads

---

## 14. Team

| Name | Role |
|---|---|
| **Eric Arora** (team lead) | Project coordination, database design and integration, repository management |
| **Mathew Vizcaino** | Backend developer |
| **Petro Zamagias** | Database tables and connecting SQL to the program |
| **Anthony Tadros** | Backend developer |
| **Aaron Du** | Full-stack developer: frontend, backend and database |

---

## 15. Reference

### API

| Method | Endpoint | Who | Description |
|---|---|---|---|
| POST | `/api/auth/register` | Anyone | `{username, password, firstName, lastName, accountType: "patient" or "therapist", specializations}` |
| POST | `/api/auth/login` | Anyone | `{username, password, accountType}` |
| POST | `/api/auth/anonymous` | Anyone | `{nickname}`. Returns a one-time `recoveryCode` |
| GET | `/api/auth/me` | Anyone | The signed-in user, or 401 |
| POST | `/api/auth/logout` | Signed in | Ends the session |
| GET | `/api/home`, `/api/resources` | Anyone | Welcome message, list of resources |
| GET | `/api/therapists` | Anyone | Verified therapists |
| GET | `/api/therapists/{id}/slots?duration=50` | Signed in | Open start times for the next 14 days |
| GET | `/api/therapist/availability` | Therapists | My weekly hours |
| PUT | `/api/therapist/availability` | Therapists | `{days: [{day: "MONDAY", ranges: [{start: "09:00", end: "17:00"}]}]}` Save my hours (quarter hours, up to 3 blocks a day) |
| GET | `/api/appointments` | Signed in | Patients: their sessions. Therapists: sessions booked with them |
| POST | `/api/appointments` | Patients | `{therapistId, scheduledTime: "2026-11-20T15:00", duration: 30 or 50}`. Rejects past times, times outside the therapist's hours, unverified therapists and double bookings |
| POST | `/api/appointments/{id}/cancel` | That patient or therapist | Cancel a scheduled session |
| GET | `/api/journal` | Patients | Their own check-ins and journal entries, newest first |
| POST | `/api/journal` | Patients | `{moodScore: 1-5, content}`. Empty `content` = a quick mood check-in. Text is crisis-checked, then encrypted. Returns `flagged` and `careTeamNotified` |
| DELETE | `/api/journal/{id}` | That patient | Delete one of their entries |
| GET | `/api/messages` | Signed in | My follow-up conversations, with unread counts |
| GET | `/api/messages/{otherUserId}` | Patient or therapist in that conversation | One conversation; marks the other person's messages read |
| POST | `/api/messages/{otherUserId}` | Same | `{content}` (max 2,000 characters). The therapist writes first; needs an active booking; encrypted like the journal |
| GET | `/api/chatbot/conversations` | Patients | My AI assistant chats, newest first |
| GET | `/api/chatbot/conversations/{id}` | That patient | One chat with its messages |
| POST | `/api/chatbot/messages` | Patients | `{conversationId (null = new chat), content}` (max 1,000 characters, 20 per hour). Returns the reply and `crisis` |
| DELETE | `/api/chatbot/conversations/{id}` | That patient | Delete a chat |
| POST | `/api/crisis/alert` | Patients | "Let my therapist know": sets `CLIENT_PROFILE.isCrisisActive` |
| GET | `/api/therapist/alerts` | Therapists | Their patients with an open alert, with `source` ("Button" or "Journal") and `raisedAt` |
| POST | `/api/therapist/alerts/{clientId}/resolve` | Therapists | Mark an alert as followed up |
| GET | `/api/therapist/patients` | Therapists | My patients, with next/last session and note counts |
| GET | `/api/therapist/patients/{clientId}/notes` | That patient's care team | All clinical notes about the patient, and my sessions with them |
| PUT | `/api/therapist/appointments/{appointmentId}/note` | That session's therapist | `{content}` (max 10,000 characters). Write or update my note |
| POST | `/api/calls/appointments/{appointmentId}/join` | That patient or therapist | Join (or rejoin) the voice call for a session, from 10 minutes before it starts. Returns the call id and connection details |
| GET | `/api/calls/{callId}?after={id}` | Same | New signals for my browser, and whether the other person is in the call |
| POST | `/api/calls/{callId}/signals` | Same | `{type: Offer, Answer, IceCandidate or Hangup, payload}` for the other browser (expires after 2 minutes) |
| POST | `/api/calls/{callId}/leave` | Same | Leave the call; the other person is told |
| GET | `/api/admin/summary` | Admins | The report (counts only) |
| GET | `/api/admin/therapists` | Admins | All therapists, waiting for verification first |
| POST | `/api/admin/therapists/{id}/verify` | Admins | Verify a therapist |
| POST | `/api/admin/therapists/{id}/revoke` | Admins | `{reason}` Remove verification |
| GET | `/api/admin/users?q=` | Admins | Search accounts by username or name (newest first, up to 200) |
| POST | `/api/admin/users/{id}/suspend` | Admins | `{reason}` Block sign-in and sign the person out everywhere |
| POST | `/api/admin/users/{id}/restore` | Admins | Allow sign-in again |
| GET | `/api/admin/activity` | Admins | The last 100 admin actions |
| GET | `/api/admin/crisis-alerts` | Admins | Every open crisis alert |
| POST | `/api/admin/crisis-alerts/{clientId}/resolve` | Admins | `{reason}` Close an alert after following up (logged) |
| GET | `/api/admin/notes` | Admins | Patients who have clinical notes (counts only) |
| POST | `/api/admin/patients/{clientId}/notes` | Admins | `{reason}` Read a patient's clinical notes (logged every time) |

### Settings (environment variables)

| Variable | Default (local) |
|---|---|
| `DB_URL` | `jdbc:mysql://localhost:3306/mental_health_db?...` |
| `DB_USERNAME` | `root` |
| `DB_PASSWORD` | `root` |
| `SEED_DEMO_DATA` | `true` (create demo accounts) |
| `DEMO_PASSWORD` | `Demo1234!` locally. Required on Cloud Run |
| `COOKIE_SECURE` | `false` (set `true` when deployed over HTTPS) |
| `APP_TIME_ZONE` | `America/New_York` |
| `JOURNAL_KEY` | *(none: a development key is used and a warning is logged; on Cloud Run the app won't start without it)*. Make one with `openssl rand -base64 32` and keep it in Secret Manager. Losing it makes old encrypted text unreadable |
| `GEMINI_API_KEY` | *(none: the assistant gives a fixed, non-AI reply)*. Key from Google AI Studio, kept in Secret Manager as `gemini-api-key` |
| `GEMINI_MODEL` | `gemini-3.5-flash-lite`. Change it when Google retires a model |
| `ADMIN_USERNAME`, `ADMIN_PASSWORD` | *(none)*. Creates the live admin account on startup if it doesn't exist (password: 12 to 72 characters). Kept in Secret Manager |
| `CALL_STUN_URLS` | Google's public STUN servers. Helps the two browsers find each other |
| `CALL_TURN_URL`, `CALL_TURN_USERNAME`, `CALL_TURN_CREDENTIAL` | *(none)*. Relay (TURN) server so calls connect on every network. `CALL_TURN_URL` can list several addresses separated by commas |

**Never commit real passwords or keys.**

---

## References

1. Talkspace, "Affordable Online Therapy with Licensed Therapists." https://www.talkspace.com/online-therapy/ (accessed 23 Oct. 2026)
2. Daylio, "Journal, Diary and Mood Tracker." https://daylio.net/ (accessed 23 Oct. 2026)
3. BetterHelp, "Get Started & Sign-up Today." https://www.betterhelp.com/get-started/ (accessed 23 Oct. 2026)
4. ScienceInsights, "When Did Mental Health Become a Thing? Its Origins," 13 Mar. 2026. https://scienceinsights.org/when-did-mental-health-become-a-thing-its-origins/ (accessed 23 Oct. 2026)

> **In crisis?** Call or text **988** (Suicide & Crisis Lifeline, US) or call **911**.
