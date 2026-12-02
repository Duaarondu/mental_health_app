# MindCare: Mental Health Support App

MindCare is a mental health web app for students, built for **CSCI-380** by team **The Ventilators**. Patients can check in on their mood, keep a private journal, book sessions with licensed therapists, message their therapist, talk to an AI wellness assistant, and get crisis help in one tap. Therapists see their schedule and get alerts when one of their patients asks for help.

> If you are in crisis, call or text **988** (Suicide & Crisis Lifeline, US) or call **911**.

Want to contribute? Read **[CONTRIBUTING.md](CONTRIBUTING.md)** for the fork and pull request workflow.

---

## Contents

1. [Features](#features)
2. [Tools and technologies](#tools-and-technologies)
3. [How it fits together](#how-it-fits-together)
4. [Project structure](#project-structure)
5. [Running the app](#running-the-app)
6. [Accounts and login](#accounts-and-login)
7. [Security and privacy](#security-and-privacy)
8. [AI assistant](#ai-assistant)
9. [API](#api)
10. [Database](#database)
11. [Deployment](#deployment)
12. [CI/CD](#cicd)
13. [Testing](#testing)
14. [Project history](#project-history)
15. [Roadmap](#roadmap)
16. [Team](#team)

---

## Features

**Patients**
- Daily **mood check-in** (1–5) and a private **journal**; entries are encrypted before they are saved
- **Book and cancel sessions** with verified therapists (30 or 50 minutes), with checks for past times, double bookings and a limit of 3 upcoming sessions
- **Follow-up messages** with their therapist (the therapist writes first; needs an active booking)
- **MindCare Assistant**: an AI chat in the bottom-right corner, with crisis detection in front of it
- **"Need help now?"** button on every page: 988 call, text and chat, 741741, 911, and "Let my therapist know"

**Anonymous users**
- "Continue anonymously" with an optional nickname; therapists only ever see the nickname
- A one-time username and recovery code to come back later
- Everything a patient can do

**Therapists**
- Dashboard with their schedule and sessions booked with them
- **Crisis alerts** from their own patients, marked as followed up when handled
- Follow-up messages to their patients
- New therapists must be verified before patients can book them

---

## Tools and technologies

| Area | Tools |
|---|---|
| **Backend** | Java 21, Spring Boot 4.1 (Spring Web MVC, Spring Data JPA / Hibernate 7, Spring Security 7, Spring Session JDBC), Maven wrapper |
| **Frontend** | React 19, Vite 8, plain CSS (responsive; desktop and phone) |
| **Database** | MySQL 8 (Google Cloud SQL in production; MySQL 8.4 in Docker locally); H2 in-memory for tests |
| **AI** | Google Gemini API (`generateContent`) through Spring's `RestClient`; model set by `GEMINI_MODEL` |
| **Encryption** | AES-256-GCM for journal entries, follow-up messages and chatbot messages; BCrypt for passwords |
| **Hosting** | **Vercel** (frontend), **Google Cloud Run** (backend, region `us-east4`), **Google Cloud SQL** (`mindcare-db`) |
| **Secrets** | **Google Secret Manager** (database password, `JOURNAL_KEY`, `DEMO_PASSWORD`, `GEMINI_API_KEY`) and Vercel environment variables. Nothing secret is in GitHub |
| **Containers** | Docker (multi-stage backend image, nginx frontend image), Docker Compose for local runs |
| **CI/CD** | GitHub Actions: tests and builds on every pull request; images published to GitHub Container Registry on merge to `main` |
| **Testing** | JUnit 5 + Spring Boot Test (65 backend tests), Playwright browser checks, standalone tests of the crisis detector on 450+ phrases |
| **Collaboration** | Git and GitHub (fork + pull request workflow, branch per feature), `gcloud` CLI for cloud work |

---

## How it fits together

```
 Browser (React app on Vercel)
    │  /api/... requests are forwarded by vercel.json, so the session cookie stays first-party
    ▼
 Spring Boot API on Google Cloud Run  ──────►  Google Gemini (AI assistant replies only)
    │   reads secrets from Secret Manager
    ▼
 MySQL on Google Cloud SQL (mindcare-db / mental_health_db)
```

- The frontend only talks to `/api/...` on its own domain. Vercel forwards those requests to Cloud Run (`frontend/vercel.json`), which also adds security headers (no framing, no MIME sniffing, strict referrer, locked-down permissions).
- The backend connects to Cloud SQL through the Cloud SQL socket factory, so no database port is open to the internet.
- Login sessions are stored in the database, so users stay signed in across restarts and across several Cloud Run servers.

---

## Project structure

```
mental_health_app/
├── src/main/java/com/mentalhealth/mentalhealth_backend/
│   ├── MentalhealthBackendApplication.java   # Starts Spring Boot (and the nightly chat clean-up)
│   ├── Home_Controller.java                  # GET /api/home
│   ├── Resource_Controller.java              # GET /api/resources
│   ├── controller/                           # Auth, appointments, therapists, crisis, journal, messages, chatbot
│   ├── service/                              # Business rules: booking, accounts, crisis alerts, encryption, messages
│   ├── chatbot/                              # AI assistant: ChatbotService, CrisisDetector, GeminiChatModel
│   ├── model/                                # Entities mapped to database/schema.sql
│   ├── repository/                           # Database queries (Spring Data JPA)
│   ├── dto/                                  # Request and response bodies
│   ├── security/                             # Roles, BCrypt, sessions, rate limits
│   └── config/DemoDataSeeder.java            # Demo accounts for presentations
├── src/test/                                 # Backend tests (H2 database)
├── frontend/
│   ├── src/api.js                            # Every call to the backend
│   ├── src/App.jsx                           # Main component and shared state
│   ├── src/components/                       # Landing, login, sign-up, patient home, mood check-in, journal,
│   │                                         # booking, messages, therapist dashboard, crisis screen, chatbot
│   ├── vercel.json                           # /api forwarding to Cloud Run + security headers
│   └── Dockerfile                            # Frontend image (nginx)
├── database/
│   ├── schema.sql                            # All tables (source of truth for new databases)
│   ├── migrations/                           # Numbered changes for existing databases + Cloud SQL script
│   └── proposals/                            # Draft tables shared with the database designer
├── Dockerfile                                # Backend image
├── docker-compose.yml                        # MySQL + backend + frontend in one command
└── .github/workflows/ci.yml                  # CI/CD pipeline
```

---

## Running the app

### Option 1: Docker (easiest, no Java or Node needed)

Install [Docker Desktop](https://www.docker.com/products/docker-desktop/), then from the project folder (this starts MySQL, the backend and the frontend):

```
docker compose up --build
```

- App: http://localhost:3000
- API: http://localhost:8080/api/resources

Stop it with `Ctrl + C`.

### Option 2: Run locally (for development)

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

## Accounts and login

| Account | How they sign in | What they can do |
|---|---|---|
| **Patient** | Username + password | Mood check-in, encrypted journal, book and cancel sessions, messages, AI assistant, crisis screen |
| **Therapist** | Username + password (Therapist toggle) | Schedule, crisis alerts from their own patients, messages. Must be verified (`USER.isVerified = TRUE`) before patients can book them |
| **Anonymous** | "Continue anonymously", with an optional nickname | Same as a patient, but therapists only see the nickname. Gets a one-time username and recovery code |

**Demo accounts** are created on startup when `SEED_DEMO_DATA=true` (the default):

| Username | Role |
|---|---|
| `dr.rivera`, `dr.okafor`, `dr.chen` | Verified therapists |
| `jordan` | Patient |

Locally their password is `Demo1234!`. On Cloud Run the password comes from `DEMO_PASSWORD` in Secret Manager and is shared privately with the team, never in GitHub. Changing `DEMO_PASSWORD` later does not change accounts that already exist. On a fully public site, set `SEED_DEMO_DATA=false`.

---

## Security and privacy

| Protection | How |
|---|---|
| Passwords | BCrypt hashes; never stored or logged in plain text |
| Sessions | HttpOnly, SameSite=Strict cookie (Secure when deployed), stored in the database, 8-hour timeout |
| Roles | Spring Security: patient-only, therapist-only and signed-in-only endpoints; users can only see and change their own data |
| Encryption at rest | Journal entries, follow-up messages and chatbot messages are encrypted with AES-256-GCM (`JOURNAL_KEY`) |
| Brute force and spam | 5 wrong passwords lock a username for 15 minutes; 10 new accounts per hour per network address (300 total); 3 upcoming sessions per patient; 20 AI messages per hour per patient |
| Secrets | Kept in Google Secret Manager and Vercel environment variables. On Cloud Run the app refuses to start without `JOURNAL_KEY` or `DEMO_PASSWORD`, so public development defaults are never used live |
| Database | `ddl-auto=validate`: the app never changes tables itself; changes go through reviewed SQL files. Cloud SQL is reached through the socket factory, not a public port |
| Web headers | `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, strict referrer policy and permissions policy (from `vercel.json`) |
| Crisis safety | The "Need help now?" button is on every page and stays visible when scrolling; the AI assistant has its own crisis checks (below) |

Limits are counted per server, so keep Cloud Run at a few instances: `gcloud run services update mindcare-api --region us-east4 --max-instances=2 --project project-9a708d40-8549-4e26-b1e`.

---

## AI assistant

The round button in the bottom-right corner (patients and anonymous users only) opens the MindCare Assistant.

1. Every message, and the last few together, is checked for crisis language **first** (`CrisisDetector`, about 100 patterns tested on 450+ phrases). If found, the patient gets a fixed safety message (988 call/text/chat, 741741, 911) and the 988 banner; the message never goes to the AI and is flagged in `CHATBOT_MESSAGE.flaggedCrisis`.
2. Otherwise the last 10 messages go to Google Gemini with MindCare's instructions (`ChatbotService.SYSTEM_PROMPT`: supportive, short, says it's an AI, no diagnosis, medication or method information). Flagged messages are never sent, and email addresses and phone numbers are replaced with placeholders.
3. Two more safety nets: if Gemini blocks a message for safety, or starts its reply with `[SAFETY]` (it is told to when it sees warning signs), the message is treated as a crisis. For 24 hours after a crisis message the AI is told to keep checking on safety, and the 988 banner stays when the chat is reopened.
4. Messages are encrypted with `JOURNAL_KEY`. Chats are deleted 30 days after their last message (nightly job at 3:30). Patients can delete a chat any time. The chat window says replies come from Google's Gemini, that nobody monitors the chat, and not to type names or personal details.
5. Limits: 1,000 characters per message and 20 messages per hour. Crisis messages always get through the hourly limit.
6. Privacy: on Google's free tier, prompts may be used by Google and read by reviewers. Use a key from a project with billing turned on for real patient data; for the class demo, use made-up messages.
7. Without `GEMINI_API_KEY` the assistant still works, with a fixed non-AI reply (crisis checks still run).

## API

| Method | Endpoint | Who | Description |
|---|---|---|---|
| POST | `/api/auth/register` | Anyone | `{username, password, firstName, lastName, accountType: "patient" or "therapist", specializations}` |
| POST | `/api/auth/login` | Anyone | `{username, password, accountType}` |
| POST | `/api/auth/anonymous` | Anyone | `{nickname}`. Returns a one-time `recoveryCode` |
| GET | `/api/auth/me` | Anyone | The signed-in user, or 401 |
| POST | `/api/auth/logout` | Signed in | Ends the session |
| GET | `/api/home`, `/api/resources` | Anyone | Welcome message, list of resources |
| GET | `/api/therapists` | Anyone | Verified therapists |
| GET | `/api/appointments` | Signed in | Patients: their sessions. Therapists: sessions booked with them |
| POST | `/api/appointments` | Patients | `{therapistId, scheduledTime: "2026-11-20T15:00", duration: 30 or 50}`. Rejects past times, unverified therapists and double bookings |
| POST | `/api/appointments/{id}/cancel` | That patient or therapist | Cancel a scheduled session |
| GET | `/api/journal` | Patients | Their own check-ins and journal entries, newest first |
| POST | `/api/journal` | Patients | `{moodScore: 1-5, content}`. Empty `content` = a quick mood check-in. Text is encrypted before it's saved |
| DELETE | `/api/journal/{id}` | That patient | Delete one of their entries |
| GET | `/api/messages` | Signed in | My follow-up conversations, with unread counts |
| GET | `/api/messages/{otherUserId}` | Patient or therapist in that conversation | One conversation; marks the other person's messages read |
| POST | `/api/messages/{otherUserId}` | Same | `{content}` (max 2,000 characters). The therapist writes first; needs an active booking; encrypted like the journal |
| GET | `/api/chatbot/conversations` | Patients | My AI assistant chats, newest first |
| GET | `/api/chatbot/conversations/{id}` | That patient | One chat with its messages |
| POST | `/api/chatbot/messages` | Patients | `{conversationId (null = new chat), content}` (max 1,000 characters, 20 per hour). Returns the reply and `crisis` |
| DELETE | `/api/chatbot/conversations/{id}` | That patient | Delete a chat |
| POST | `/api/crisis/alert` | Patients | "Let my therapist know": sets `CLIENT_PROFILE.isCrisisActive` |
| GET | `/api/therapist/alerts` | Therapists | Their patients who asked for help |
| POST | `/api/therapist/alerts/{clientId}/resolve` | Therapists | Mark an alert as followed up |

---

---

## Database

Designed by Eric (database designer). The tables are defined in [`database/schema.sql`](database/schema.sql):

| Group | Tables |
|---|---|
| Accounts | `USER` (with `isActive`, `isVerified`), `CLIENT_PROFILE` (crisis flag), `THERAPIST_PROFILE` (specializations, `verifiedBy`, `verifiedAt`) |
| Care | `APPOINTMENT`, `SESSION_NOTES`, `JOURNAL_ENTRY`, `FOLLOW_UP_MESSAGE` |
| AI assistant | `CHATBOT_CONVERSATION`, `CHATBOT_MESSAGE` |
| Voice calls (next version) | `CALL_SESSION`, `CALL_PARTICIPANT`, `CALL_SIGNAL` |
| Admin (next version) | `ADMIN_ACTION_LOG` |
| Sessions | `SPRING_SESSION`, `SPRING_SESSION_ATTRIBUTES` (created automatically) |

Hibernate does not create or change tables (`ddl-auto=validate`); it only checks that the Java `@Entity` classes match them, and the app refuses to start if they don't. Tests and CI use an in-memory H2 database (`src/test/resources/application-test.properties`), so they don't need MySQL.

### Settings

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

**Never commit real passwords or keys.**

### Database changes

New tables go into `database/schema.sql` (used for fresh databases) **and** into a numbered script in `database/migrations/` for databases that already exist. Run the script once on the live database **before** deploying code that needs it.

| Script | Adds |
|---|---|
| `002_follow_up_messages.sql` | `FOLLOW_UP_MESSAGE` table for therapist follow-up messages |
| `003_next_version.sql` | Eric's tables for admin login, the AI assistant and voice calls, plus `USER.isActive` and therapist verification columns. Run once only |

Run one on the live Cloud SQL database (needs only your `gcloud` login, no MySQL client or password):
```
bash database/migrations/run-on-cloud-sql.sh database/migrations/003_next_version.sql
```

Local Docker: run the script against the `mysql` container, or rebuild the tables with `docker compose down -v` then `docker compose up -d mysql` (this deletes local data).

---

## Deployment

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

Turning the AI assistant on (once):
```
# 1. Create a key at https://aistudio.google.com/apikey, then:
read -rs GEMINI_KEY    # paste the key and press Enter (nothing is shown)
printf '%s' "$GEMINI_KEY" | gcloud secrets create gemini-api-key --data-file=- --project project-9a708d40-8549-4e26-b1e; unset GEMINI_KEY
SA=$(gcloud run services describe mindcare-api --region us-east4 --project project-9a708d40-8549-4e26-b1e --format='value(spec.template.spec.serviceAccountName)')
SA=${SA:-$(gcloud projects describe project-9a708d40-8549-4e26-b1e --format='value(projectNumber)')-compute@developer.gserviceaccount.com}
gcloud secrets add-iam-policy-binding gemini-api-key --member="serviceAccount:$SA" --role=roles/secretmanager.secretAccessor --project project-9a708d40-8549-4e26-b1e
# 2. Deploy with the key:
gcloud run deploy mindcare-api --source . --region us-east4 --project project-9a708d40-8549-4e26-b1e --update-secrets GEMINI_API_KEY=gemini-api-key:latest
```

---

## CI/CD

The pipeline in `.github/workflows/ci.yml` runs automatically:

| When | What happens |
|---|---|
| A pull request is opened or updated | Backend tests run (`./mvnw verify`, Java 21), the frontend is built (Node 22), and both Docker images are built. The PR shows ✅ or ❌ |
| Code is merged into `main` | All of the above, then the Docker images are published to GitHub Container Registry (see **Packages** on the repo page) |

Only merge a pull request when it shows ✅.

---

## Testing

| What | How |
|---|---|
| Backend (65 tests) | `./mvnw verify`. Covers sign-up and login, login lockout, rate limits, booking rules, journal encryption, follow-up messages, and the AI assistant (crisis handling, privacy, limits, errors, clean-up) with a fake AI so no real calls are made |
| Crisis detection | Tested on 450+ real-world phrases: 245 of 246 risk phrases caught, 2 of 206 everyday phrases flagged by mistake (e.g. "I cut myself shaving"; a false alarm only shows support numbers) |
| Frontend | `npm run build` in CI. The chat window was checked in a real browser (Playwright) at desktop and phone sizes: sending, history, errors, crisis banner, keyboard use and screen-reader labels |
| Database | `schema.sql` and migration 003 were run on a real MySQL-compatible database before merging |

---

## Project history

| Stage | What was added |
|---|---|
| Starting point | Spring Boot app with home, resources and in-memory appointments |
| Docker + Git | Dockerfiles, Docker Compose, fork + pull request workflow (`CONTRIBUTING.md`) |
| CI/CD | GitHub Actions: tests, frontend build, Docker images published to GitHub Container Registry |
| Database | MySQL schema from the database designer, JPA entities with `ddl-auto=validate` |
| Login system | Patient, therapist and anonymous accounts, BCrypt, database-backed sessions |
| Patient features | Landing page, dashboard, mood check-in, encrypted journal, booking, crisis screen with therapist alerts |
| Going live | Cloud SQL, Cloud Run, Vercel with `/api` forwarding, secrets in Secret Manager |
| Security hardening | Login lockout, sign-up and booking limits, required secrets on Cloud Run, security headers |
| Follow-up messages | Therapist ↔ patient messages (migration 002) |
| Next-version database | Eric's tables for AI chat, voice calls and admin (migration 003) |
| AI assistant | Gemini-powered chat with layered crisis detection, encryption and privacy notice |

---

## Roadmap

- **Join voice call** for booked sessions (tables ready: `CALL_SESSION`, `CALL_PARTICIPANT`, `CALL_SIGNAL`)
- **Admin login**: verify therapists, deactivate accounts, with every action recorded in `ADMIN_ACTION_LOG`
- **Mood trend chart** on the patient dashboard

---

## Team

**The Ventilators**, CSCI-380. Team lead: Eric Arora. Database design: Eric. Full-stack development: Aaron.

If you are in crisis, call or text **988** (Suicide & Crisis Lifeline, US) or call **911**.
