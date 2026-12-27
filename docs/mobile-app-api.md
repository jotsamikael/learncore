# Mobile app: screens and endpoints

Mockups: https://claude.ai/artifact/681HtsbneMe66rpw2F7SFh

This is a proposal. Nothing described as **new** or **change** is built yet.
All paths start with `/api/v1`. The app is built for one academy, so its slug (`objectif600`) is fixed in the app and sent as `X-Tenant-Slug` on register and login.

## 1. Fix this first: students cannot read any content

The `STUDENT` role has no permission on categories, questions, options, daily quizzes or weekly quizzes (`DataSeeder`). The app gets a 403 on all of them today.

Do not simply add those permissions. The admin responses contain the answers (`QuestionOptionResponseDto.correct`, `GetQuestionResponse.writtenAnswerConfig`), so a student could read the weekly exam's answers. Give students their own endpoints and DTOs, as listed below.

## 2. Screens and endpoints

| Screen | Endpoint | Status |
|---|---|---|
| Splash | `GET /tenants/public/{slug}`, `POST /auth/refresh` | exists |
| Connexion | `POST /auth/login`, `/auth/forgot-password?tenant=`, `/auth/reset-password?tenant=` (body: `email`, `token`, `newPassword`) | exists |
| Créer un compte | `POST /auth/register` (body: `username`, `email`, `password`; first name, last name and birth date are optional) | exists |
| Code d'activation | `POST /auth/activate-account?tenant=` (body: `email`, `token`), `/auth/resend-activation?tenant=` | exists |
| Accueil | `GET /student/home` | **new** |
| Test du jour, series, lesson exercises | `POST /quiz-sessions` | exists |
| End of any quiz | `POST /quiz-sessions/{uuid}/submission` | **new** |
| Résultats | `GET /quiz-sessions/{uuid}/result` | **new** |
| Mes réponses | `GET /quiz-sessions/{uuid}/review` | **new** |
| Cours | `GET /student/categories` | **new** |
| Parcours | `GET /lesson-path?categoryUuid=` | exists |
| Leçon | `GET /lesson-path/lessons/{uuid}` | exists |
| End of a lesson | `POST /lesson-path/lessons/{uuid}/complete` | change: award XP |
| Examen de la semaine | `GET /weekly-quizzes/current` | **new** |
| Mini-jeu | `POST /mini-games/{code}/results` | **new** |
| Statistiques mini-jeux | `GET /stats/mini-games` | **new** |
| Classement | `GET /student/leaderboard?period=DAY\|WEEK\|MONTH\|ALL` | **new** |
| Profil | `GET /student/profile` | **new** |
| Enregistrées | `GET /bookmarks` | change: add the category |
| Bookmark button | `POST /bookmarks`, `DELETE /bookmarks/{uuid}` | exists |
| Réglages | `PATCH /users/me`, `POST /auth/change-password`, `POST /auth/logout` | exists |
| Réglages, notifications | `PUT /student/notifications` | **new** |
| Réglages, delete account | `DELETE /users/me` | **new** |

Total: 12 new endpoints and 2 to change.

### How this differs from the slides

| Slide | Proposal | Why |
|---|---|---|
| `/student/last-activity` | `GET /student/home` | Home also needs the streak, daily test, lesson and exam. One call instead of five. |
| `GET /quiz/{category_uuid}` | `POST /quiz-sessions` | Starting a quiz creates a session, so it must be a POST. The same endpoint covers every quiz type. |
| `POST /quiz/{quiz_uuid}` | `POST /quiz-sessions/{uuid}/submission` | The session identifies the student's attempt, not only the quiz. |
| `POST /lesson/...` | `GET /lesson-path...` | Reading is a GET, and these endpoints already exist. |
| Mini-games as categories | Fixed games in the app | The app generates "17 × 6" itself. There are no questions to store. |

## 3. One quiz flow for everything

**Where the correction happens**

| Type | Question types | Corrected by | Answers sent to the phone |
|---|---|---|---|
| `DAILY`, `TRAINING`, `LESSON` | MCQ, true/false | the phone, instantly | yes |
| `WEEKLY` | all types | the server only | **never** |

The server recalculates every score, even when the phone already showed it. XP and rankings never rely on a score sent by the phone.

### Start: `POST /quiz-sessions`

```json
{ "sessionType": "TRAINING", "categoryUuid": "ca-1", "mode": "RANDOM",
  "difficulty": null, "questionCount": 15 }
```

- Training only, all optional: `categoryUuid` (sub-categories included), `mode` (`RANDOM`, `MISTAKES` or `BOOKMARKS`), `difficulty`, `questionCount` (1 to 50, 15 by default).
- `LESSON` takes a `lessonUuid`.
- `DAILY` and `WEEKLY` need nothing else: the server finds the current quiz. A second call returns the same session.

```json
{ "uuid": "qs-1", "sessionType": "TRAINING", "status": "IN_PROGRESS", "startedAt": "2026-12-22T10:00:00", "timeLimitSeconds": null,
  "questions": [{
    "uuid": "qu-1", "position": 1, "questionType": "MCQ", "difficultyLevel": "MEDIUM",
    "questionText": "<p>...</p>", "imageUrl": null, "categoryUuid": "ca-1", "categoryName": "Calcul",
    "multipleAnswers": false, "answerFormat": null, "bookmarkUuid": null,
    "options": [{ "uuid": "op-1", "optionText": "80 €", "imageUrl": null }],
    "correction": { "correctOptionUuids": ["op-1"], "explanation": "<p>...</p>" }
  }] }
```

For `WEEKLY`, `correction` is always `null` and `timeLimitSeconds` is set. The exam is open for 7 days from `week_start`. Training never draws questions from the current exam or a later one.

### Submit: `POST /quiz-sessions/{uuid}/submission`

```json
{ "finishedAt": "2026-12-22T10:36:20Z", "durationSeconds": 2180,
  "client": { "appVersion": "1.0.0", "platform": "ANDROID", "wentOffline": true },
  "answers": [
    { "questionUuid": "qu-1", "selectedOptionUuids": ["op-1"], "answerText": null, "timeSpentSeconds": 42 },
    { "questionUuid": "qu-2", "selectedOptionUuids": [], "answerText": "61", "timeSpentSeconds": 75 }
  ] }
```

Response: `200` with `"status": "GRADED"` and the result, or `202` with `"status": "GRADING"`.

```json
{ "uuid": "qs-1", "status": "GRADED", "totalQuestions": 15, "correctAnswers": 12,
  "scorePercentage": 80.00, "durationSeconds": 2180, "xpEarned": 24 }
```

While `GRADING`, `correctAnswers` and `scorePercentage` are `null` and `xpEarned` is 0. This happens only if an answered question has no grader yet (anything except MCQ, true/false and `EXACT_MATCH`).

- **Required:** only `answers`. `finishedAt` needs a time zone (`Z` or `+01:00`). Impossible times are corrected by the server, not refused.
- **Correction:** an MCQ needs every right option and no wrong one. MCQ and true/false are worth 1 point, a written question its `maxScore`. `scorePercentage` is based on points.
- **Late exam:** answers are accepted until 24 hours after the exam closes, then refused with `400`.
- **Do not retry a `400` or `404`:** sending the same body again gives the same answer. Retry on a network error or a `5xx`.

- **Deleting the phone's copy:** delete it on either response, because both mean the answers are saved. Your slide waits for the correction, but that keeps data on the phone longer without making it safer.
- **Sending twice is safe:** the first submission counts, and later ones return the same status. The phone can retry freely after losing the network.
- **Skipped question:** no options and no text, or left out of `answers`. It scores 0 but does not count as a mistake in the statistics.

### Result and review

`GET .../result` returns `status`, `totalQuestions`, `correctAnswers`, `scorePercentage`, `durationSeconds`, `xpEarned`, `rank`, `participants` and `byCategory[]`.

`GET .../review` returns, for each question, the text, options, my answer, the right answer, `score`, `maxScore` and the explanation. It is refused until the session is submitted. For the weekly exam, also refuse it until the exam closes, otherwise a student can share the answers.

## 4. Other new responses

**`GET /student/home`**

```json
{ "username": "Inès_600", "xp": 2340, "level": 3,
  "streak": { "days": 5, "activeDates": ["2026-12-21", "2026-12-22"] },
  "dailyQuiz": { "available": true, "questionCount": 10, "completed": false, "sessionUuid": null },
  "todayLesson": { "uuid": "ls-1", "title": "Variations en pourcentage", "categoryName": "Calcul",
                   "position": 3, "totalLessons": 8, "estimatedReadMinutes": 6 },
  "weeklyQuiz": { "available": true, "closesAt": "2026-12-27T23:59:00", "status": "NOT_STARTED" },
  "lastActivity": { "sessionUuid": "qs-9", "label": "Logique", "questionCount": 15, "scorePercentage": 80 } }
```

`todayLesson` needs no new table: it is the next available lesson in the last subject the student worked on.

**`GET /student/categories`**: top-level categories only, each with `uuid`, `name`, `slug`, `imageUrl`, `completedLessons`, `totalLessons`, `mistakesToReview`.

**`GET /weekly-quizzes/current`**: `uuid`, `weekStart`, `closesAt`, `durationMinutes`, `questionCount`, `myStatus`, `sessionUuid`.

**`GET /student/profile`**: `username`, `avatarUrl`, `xp`, `level`, `xpToNextLevel`, `streakDays`, `sessionsToday`, `studySeconds`, `bestCategory`, `mastery[]`, `subscriptionType`, `notifications`.

**`GET /student/leaderboard`**: `top[]` (`rank`, `username`, `avatarUrl`, `xp`) and `me` (`rank`, `xp`, `xpToNextRank`). The current `/leaderboard-entries` returns only a `userUuid`, so the app could not display names. Never return emails or real names here.

**`POST /mini-games/{code}/results`**: `score`, `correct`, `total`, `durationSeconds`, `playedAt`, and a `clientResultId` so that a retry is not counted twice. Codes: `MENTAL_MATH`, `DIVISIBILITY`, `LETTER_RANK`, `PRIMES`. The score comes from the phone and can be faked, so give little or no XP for it.

## 5. Database changes

| Table | Change | Used for |
|---|---|---|
| `quiz_session` | `status` (`IN_PROGRESS`, `GRADING`, `GRADED`), `lesson_id` and the `LESSON` type added (V7); `submitted_at` and client details added (V8) | whole quiz flow |
| `quiz_session_answers` | created with session, question, position (V7); answer text, time spent, correct, score, max score added (V8). Rows are created at the start, so the server knows which questions it drew | correction, review |
| `quiz_session_answer_options` | added (V8): chosen options | MCQ with several right answers |
| `xp_events` | added (V8): student, amount, source, source uuid (unique together), date | leaderboard by period, streak, no double XP |
| `weekly_quiz` | `duration_minutes` added (V7); it closes 7 days after `week_start`, so no `closes_at` column | weekly exam |
| `mini_game_results` | new | mini-game statistics |
| `student_devices` | new: push token, platform; notification choices | notifications |
| `question` | `explanation` from `VARCHAR(512)` to `TEXT` | step-by-step corrections |

`user_question_stats` is updated by each submission: "Mes erreurs" and the mastery bars depend on it.

XP rules, from the MVP spec: 2 per correct answer, +10 for the daily test, +50 for the weekly exam, level = `floor(xp / 1000) + 1`. An empty submission earns no bonus. The spec gives no value for completing a lesson; its exercises earn 2 per correct answer.

## 6. Build order

1. **Quiz core:** the tables `quiz_session_answers` and `xp_events`, start, submission, result, review. Everything else depends on it.
2. **Daily test and home:** `/student/home`, streak.
3. **Lessons and training:** `/student/categories`, the three training modes, XP for lessons.
4. **Weekly exam:** `/weekly-quizzes/current`, timer, offline sending.
5. **Profile and leaderboard.**
6. **Mini-games, notifications, account deletion.** Do account deletion before the store release: Apple and Google both require it for apps that let people create accounts.

The app can already be built for access, the lesson path and lesson reading, because those endpoints exist.

**Written answers:** only `EXACT_MATCH` has a grader today. Limit the first weekly exams to MCQ, true/false and `EXACT_MATCH`. They are corrected immediately, so no queue is needed yet. The `GRADING` status leaves room for one when keyword, rubric or AI correction arrives.

**Formulas:** question and lesson texts are HTML with LaTeX. Choose a mobile component that displays both, and test it early with real questions.

## 7. Decisions for you

1. **Time limit when offline.** Currently: the phone enforces the 40 minutes, and the server accepts submissions up to 24 hours after closing (`WeeklyQuiz.submissionDeadline`).
2. **Exam scoring.** The mockup shows a percentage. A score out of 600 needs its own calculation rule.
3. **Guest mode.** It is on your slide, but I left it out: guests have no account, so XP, streaks and results have nowhere to go.
4. **Subscription.** `SubscriptionType` only contains `FREE`, so the app shows "Gratuit" with no purchase screen. Payments are a separate project.
5. **Academy colours.** A second academy needs its own colour. Adding `primary_color` to `tenants` would be enough.
