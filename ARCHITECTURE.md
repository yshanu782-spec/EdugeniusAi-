# EduGenius AI — Architecture, Database Design & Phased Roadmap

> **Tagline:** Learn Smarter. Understand Faster. Achieve More.
> **Current Platform:** Android (Kotlin, Jetpack Compose, Material 3, Firebase AI Logic, Firebase Firestore, Credential Manager Google Sign-In)

## 1. Platform Scope Notice
This workspace is an **Android (Gradle + Kotlin + Jetpack Compose)** project backed by **Firebase**. Features that require a dedicated web server (Next.js/PostgreSQL/Prisma), SMS OTP gateway, Email/Password auth toggle, Razorpay webhook verification, Firebase Storage for large multi-format binary files, or a separate Web Admin Panel are documented below for a companion backend phase and are **never mocked**.

## 2. Implemented Features (Real & Working)
| Module | Status | Implementation |
| --- | --- | --- |
| Authentication | Working | Google Sign-In via Jetpack Credential Manager (`GetSignInWithGoogleOption`) + silent startup auto sign-in |
| Student Onboarding & Profile | Working | Name, Email, Mobile Number, Target Exam persisted in Firestore `/users/{uid}/profile/details` |
| Student Dashboard | Working | Live Firestore stats, daily tasks, exam countdowns, recent handbooks, AI tool shortcuts, Free-plan AI request usage meter |
| AI Notes Generator | Working | `gemini-4-hydrogen` (`ThinkingLevel.LOW`) + `gemini-3.5-flash-lite` failover, structured JSON, EN/HI, Exam Handbook / Quick Revision / Deep Concept styles |
| YouTube Lecture Analyzer | Working | Real YouTube oEmbed metadata fetcher (title, channel, thumbnail) + honest note that captions must be pasted when unavailable |
| Document & Photo Analyzer | Working | Zero-permission Android Photo Picker (multimodal vision) + on-device plain-text file picker (`TXT`/`MD`) |
| Visual Mind Map | Working | Zoomable/pannable Bézier interactive concept tree + optional AI Mind Map Infographic via `gemini-nano-banana-2.1` (requires Firebase Blaze plan) |
| Quick Quiz & Results | Working | Configurable length (3–20 Qs), animated 4-option MCQs, instant explanation, animated score ring, confetti, Excellent/Good/Keep Practicing rating, Firestore attempt history |
| Flashcards | Working | Interactive flip/expand recall cards inside every handbook |
| AI Tutor / Doubt Solver / Homework Helper | Working | Standalone multi-turn streaming chat with mode switcher (`TUTOR`, `DOUBT`, `HOMEWORK`), class level, EN/HI/Hinglish selector, photo question upload, Firestore history |
| Exam Preparation Center | Working | User-configured exam countdowns (`UPSC`, `SSC`, `NEET`, `JEE`, `CUET`, `Banking`, `Railway`, `Boards`, etc.) + weak-topic tracking derived from real quiz attempts |
| Study Planner | Working | Daily tasks with subject tags, priority, completion tracking & progress bar persisted in Firestore |
| Personal Study Library | Working | Search, filter (All, Bookmarked, Revised, EN, HI), edit title/exam, delete, A4 2-column printable PDF export & Print Manager |
| Security Rules | Verified | Zero-trust per-user Firestore rules tested against local emulator (`firestore.test.js`) and deployed |

## 3. Firestore Database Schema
- `/users/{userId}/profile/{docId}` — Student name, email, mobile number, target exam
- `/users/{userId}/notes/{noteId}` — Structured handbooks, sections, keyTerms, worked examples, flashcards, bookmark/revised flags
- `/users/{userId}/notes/{noteId}/messages/{messageId}` — Per-handbook doubt assistant messages
- `/users/{userId}/quizAttempts/{attemptId}` — Immutable quiz score attempts & ratings
- `/users/{userId}/studyTasks/{taskId}` — Daily study planner tasks (subject, priority, done, dueLabel)
- `/users/{userId}/examGoals/{goalId}` — User-configured exam goals & countdown dates
- `/users/{userId}/tutorMessages/{messageId}` — Standalone AI Tutor / Doubt Solver / Homework Helper history
- `/users/{userId}/usage/{periodId}` — Monthly AI request usage counter for transparent quota visibility

## 4. Future Companion Backend / Web Phases (Not Mocked Here)
1. **Next.js + PostgreSQL + Prisma Web/PWA:** Mirror the Firestore schema for web/iOS/desktop access.
2. **Email/Password + Forgot Password + Phone OTP:** Enable Email/Password & Phone Auth providers in Firebase Console (with verified SMS billing/template setup).
3. **Large DOCX / PPTX / Scanned PDF OCR Pipeline:** Add server-side parsing (Apache Tika / PyMuPDF / Document AI) + private object storage.
4. **Monetization & Payments (Razorpay):** Server-side order creation, HMAC signature verification, secure webhooks, and entitlement provisioning before unlocking Premium limits.
5. **Role-Based Admin Dashboard:** Separate RBAC-protected admin console for user management, quota tuning, verified PYQ banks, analytics, and audit logs.
6. **Scheduled Notifications:** Push notifications via FCM with user preference controls.
