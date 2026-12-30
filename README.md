# SyllabiAI — AI-Supervised Android Classroom

An offline-first native Android study helper built with **Kotlin**, **Jetpack Compose (Material 3)**, **Room**, **Hilt**, **DataStore**, **PDFBox-Android**, **Auth0**, and the **Gemini Interactions API (`gemini-helium`)**.

## Implemented (Phase 0 & Phase 1 MVP)

- **Offline-First Room Database:** `courses`, `modules`, `study_materials`, `assignments`, `announcements`, and `chat_messages` (`SyllabiDatabase`).
- **PDF & Plain-Text Syllabus Ingestion:** Pick PDF/TXT files via Android Storage Access Framework or paste syllabus text (`PdfSyllabusExtractor`).
- **AI Course Structuring (Dev Client + Offline Fallback):** `GeminiDevCourseService` calls `POST https://generativelanguage.googleapis.com/v1/interactions` with `gemini-helium` and structured JSON output when a dev API key is configured, falling back to `LocalSyllabusFallbackParser` offline.
- **Google Classroom-Inspired UI:**
  - **My AI Classrooms** dashboard with course cards, progress bars, and sample CS 201 loader
  - **Course Workspace** with 4 tabs: **Stream**, **Classwork** (expandable weekly modules + study guides), **Tasks**, and **AI Tutor**
  - **Study Planner & To-Do** across all courses
  - **Account & Dev AI Settings**

## Completing Auth0 Automatic Setup

Once Auth0 credentials (`AUTH0_DOMAIN` + `AUTH0_API_TOKEN`, or `AUTH0_CLIENT_ID` + `AUTH0_CLIENT_SECRET`) are added via **Settings > Environment** and Auth0 CLI setup is confirmed, we will:
1. Install `auth0` CLI (`v1.40.0`) into `~/.local/bin` and create the Native Auth0 application.
2. Write `com_auth0_client_id`, `com_auth0_domain`, and `com_auth0_scheme` into `app/src/main/res/values/strings.xml`.
3. Add `com.auth0.android:auth0:4.3.2` and manifest placeholders in `app/build.gradle.kts`, and wire `WebAuthProvider` + `SecureCredentialsManager` into `AuthRepository`.
