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
| Connexion | `POST /auth/login` | exists |
| Mot de passe oublié | `POST /auth/forgot-password?tenant=` (body: `email`) | exists |
| Nouveau mot de passe | `POST /auth/reset-password?tenant=` (body: `email`, `token`, `newPassword`) | exists |
| Créer un compte | `POST /auth/register` (body: `username`, `email`, `password`; first name, last name and birth date are optional) | exists |
| Code d'activation | `POST /auth/activate-account?tenant=` (body: `email`, `token`), `/auth/resend-activation?tenant=` | exists |
| Accueil | `GET /student/home` | exists |
| Test du jour, series, lesson exercises | `POST /quiz-sessions` | exists |
| End of any quiz | `POST /quiz-sessions/{uuid}/submission` | exists |
| Résultats | `GET /quiz-sessions/{uuid}/result` | exists |
| Mes réponses, answer detail | `GET /quiz-sessions/{uuid}/review` | exists |
| Cours | `GET /student/categories` | exists |
| Parcours | `GET /lesson-path?categoryUuid=` | exists |
| Leçon | `GET /lesson-path/lessons/{uuid}` | exists |
| End of a lesson | `POST /lesson-path/lessons/{uuid}/complete` (no body) | exists |
| Examen de la semaine | `GET /weekly-quizzes/current` | exists |
| S'entraîner, mini-games | `GET /mini-games` | exists |
| Mini-jeu | `GET /mini-games/{uuid}/questions` (`SPEED_QUIZ` only), `POST /mini-games/{uuid}/results` | exists |
| Statistiques mini-jeux | `GET /stats/mini-games` | exists |
| Classement | `GET /student/leaderboard?period=DAY\|WEEK\|MONTH\|ALL` | exists |
| Profil | `GET /student/profile` | exists |
| Enregistrées | `GET /bookmarks` | exists |
| Bookmark button | `POST /bookmarks`, `DELETE /bookmarks/{uuid}` | exists |
| Popup : signaler un problème | `POST /question-reports` | exists |
| Réglages | `GET /student/profile` | exists |
| Modifier mon profil, photo popup | `GET /users/me`, `PATCH /users/me` (form-data: `username`, `firstname`, `lastname`, `avatar`) | exists |
| Mot de passe | `POST /auth/change-password` (body: `currentPassword`, `newPassword`), then sign in again | exists |
| Se déconnecter popup | `POST /auth/logout` | exists |
| Abonnement | `GET /student/profile` (`subscriptionType`); buying Pro | purchase **not built** |
| Réglages, notifications | `PUT /student/notifications` | exists |
| After sign-in, before sign-out | `PUT /student/devices`, `DELETE /student/devices` | exists |
| Réglages, delete account | `DELETE /users/me` | exists |

Total: 14 new endpoints and 2 to change.

### How this differs from the slides

| Slide | Proposal | Why |
|---|---|---|
| `/student/last-activity` | `GET /student/home` | Home also needs the streak, daily test, lesson and exam. One call instead of five. |
| `GET /quiz/{category_uuid}` | `POST /quiz-sessions` | Starting a quiz creates a session, so it must be a POST. The same endpoint covers every quiz type. |
| `POST /quiz/{quiz_uuid}` | `POST /quiz-sessions/{uuid}/submission` | The session identifies the student's attempt, not only the quiz. |
| `POST /lesson/...` | `GET /lesson-path...` | Reading is a GET, and these endpoints already exist. |
| Mini-games as categories | Game types in the app, games in the database | Each academy chooses its own games. A new academy needs no app release, only a new game type does. |

## 3. One quiz flow for everything

**Where the correction happens**

| Type | Question types | Corrected by | Answers sent to the phone |
|---|---|---|---|
| `DAILY`, `TRAINING`, `LESSON` | MCQ, true/false | the phone, instantly | yes |
| `WEEKLY` | all types | the server only | **never** |
| `DIAGNOSTIC` | MCQ, true/false | the server only | no, only in the review |

The server recalculates every score, even when the phone already showed it. XP and rankings never rely on a score sent by the phone.

### Start: `POST /quiz-sessions`

```json
{ "sessionType": "TRAINING", "categoryUuid": "ca-1", "mode": "RANDOM",
  "difficulty": null, "questionCount": 15 }
```

- Training only, all optional: `categoryUuid` (sub-categories included), `mode` (`RANDOM`, `MISTAKES`, `BOOKMARKS` or `REVIEW`), `difficulty`, `questionCount` (1 to 50, 15 by default).
- `REVIEW` draws the questions whose review day has come. `programmeItemUuid` starts a step of the programme of the day, which then decides of everything else: see `guided-programme-api.md`.
- `LESSON` takes a `lessonUuid`.
- `DIAGNOSTIC` (the starting test) needs nothing else: 4 questions per subject, once per student. A second call returns the same session.
- `DAILY` and `WEEKLY` need nothing else: the server finds the current quiz. A second call returns the same session.
- Every student gets the same daily or weekly quiz. Once a first student has started it, staff can no longer add, remove or reorder its questions, or change its date (`400`).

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

For `WEEKLY`, `correction` is always `null` and `timeLimitSeconds` is set. For `DIAGNOSTIC`, `correction` is `null` too, but there is no time limit and the review opens as soon as the test is submitted. The exam is open for 7 days from `week_start`. Training never draws questions from an exam that still accepts answers or a later one.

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

While `GRADING`, `correctAnswers` and `scorePercentage` are `null` and `xpEarned` is 0. This happens when the AI has written answers to grade (`RUBRIC`, `AI` and `SEMANTIC_SIMILARITY`), usually for a few seconds. Ask `GET .../result` again until the status is `GRADED`. If the AI is unavailable, the server keeps trying for about a day.

- **Required:** only `answers`. `finishedAt` needs a time zone (`Z` or `+01:00`). Impossible times are corrected by the server, not refused.
- **Correction:** an MCQ needs every right option and no wrong one. MCQ and true/false are worth 1 point, a written question its `maxScore`. `scorePercentage` is based on points.
- **Late exam:** answers are accepted until 24 hours after the exam closes, then refused with `400`.
- **Do not retry a `400` or `404`:** sending the same body again gives the same answer. Retry on a network error or a `5xx`.

- **Deleting the phone's copy:** delete it on either response, because both mean the answers are saved. Your slide waits for the correction, but that keeps data on the phone longer without making it safer.
- **Sending twice is safe:** the first submission counts, and later ones return the same status. The phone can retry freely after losing the network.
- **Skipped question:** no options and no text, or left out of `answers`. It scores 0 but does not count as a mistake in the statistics.

### Result and review

Both return `400` until the quiz is submitted, and `404` for another student's session.

`GET .../result`

```json
{ "uuid": "qs-1", "sessionType": "WEEKLY", "status": "GRADED", "completedAt": "2026-12-22T10:36:20",
  "totalQuestions": 15, "correctAnswers": 12, "scorePercentage": 80.00, "durationSeconds": 2180, "xpEarned": 74,
  "rank": 3, "participants": 41, "reviewAvailableAt": "2026-12-29T00:00:00",
  "byCategory": [{ "categoryUuid": "ca-1", "categoryName": "Calcul", "totalQuestions": 5, "correctAnswers": 4 }] }
```

- `rank` and `participants`: `DAILY` and `WEEKLY` only, otherwise `null`. Equal scores share the same rank. They change while other students submit.
- `reviewAvailableAt`: `WEEKLY` only. Before this moment, hide the "Mes réponses" button or show the date.
- `byCategory`: one row per subject. The questions of its competencies count for it.
- While `GRADING`: scores and rank are `null`, `xpEarned` is 0, `byCategory` is empty.

`GET .../review`

```json
{ "uuid": "qs-1", "sessionType": "DAILY", "status": "GRADED",
  "items": [{
    "question": { "uuid": "qu-1", "position": 1, "...": "same shape as in Start, always with its correction" },
    "myAnswer": { "answered": true, "selectedOptionUuids": ["op-2"], "answerText": null,
                  "timeSpentSeconds": 42, "correct": false, "score": 0.00, "maxScore": 1.00,
                  "feedback": null, "excluded": false },
    "referenceAnswer": null
  }] }
```

- `referenceAnswer`: written questions only.
- `feedback`: the AI's comment, in the language of the student's answer. `null` for answers graded without the AI.
- `excluded`: `true` when the AI never managed to grade the answer. It has no score and does not count in `scorePercentage`. If nothing could be graded, `scorePercentage` and `rank` stay `null` even though the status is `GRADED`.
- **Weekly exam:** refused with `400` until `reviewAvailableAt`, 24 hours after the exam closes. Late answers are accepted until then, so an earlier review could be shared. Training leaves these questions out for the same period.

## 4. Other new responses

**`GET /student/home`**

```json
{ "username": "Inès_600", "xp": 2340, "level": 3,
  "streak": { "days": 5, "activeDates": ["2026-12-21", "2026-12-22"] },
  "dailyQuiz": { "available": true, "questionCount": 10, "completed": false, "sessionUuid": null },
  "todayLesson": { "uuid": "ls-1", "title": "Variations en pourcentage", "categoryUuid": "ca-1", "categoryName": "Calcul",
                   "position": 3, "totalLessons": 8, "estimatedReadMinutes": 6 },
  "weeklyQuiz": { "available": true, "closesAt": "2026-12-28T00:00:00", "status": "NOT_STARTED", "sessionUuid": null },
  "lastActivity": { "sessionUuid": "qs-9", "sessionType": "TRAINING", "label": "Logique", "questionCount": 15,
                    "status": "GRADED", "scorePercentage": 80, "completedAt": "2026-12-22T10:36:20" },
  "goal": { "examDate": "2027-03-20", "daysLeft": 88 }, "officialScoreDue": false, "diagnosticStatus": "NOT_STARTED",
  "programme": { "totalItems": 4, "doneItems": 1, "remainingMinutes": 32 } }
```

- `streak`: a day counts when the student finishes a quiz with at least one answer, or completes a lesson. A day without activity yet does not break the streak until midnight. `activeDates` covers the current week, from Monday.
- `dailyQuiz`, `weeklyQuiz`: `available` is `false` when there is none, or when it has no usable question. `status` is `NOT_STARTED`, `IN_PROGRESS`, `GRADING` or `GRADED`.
- `todayLesson`: the next available lesson in the last subject the student worked on. If that subject has none left, the one before it, then the subjects never opened. `null` when no lesson is available.
- `lastActivity`: the last submitted quiz, or `null`. `label` is `null` when the quiz covers several subjects: use `sessionType` instead.
- `goal`: `null` until the student saves one: open "Mon objectif". `officialScoreDue`: `true` from the day after the exam until they give a score: open the popup. Both calls are described in `guided-programme-api.md`.
- `diagnosticStatus`: the starting test, `NOT_STARTED`, `IN_PROGRESS` or `GRADED`. `null` when no question is available: do not offer it.
- `programme`: the programme of the day. `totalItems` is 0 when there is nothing to do.

**`GET /student/categories`**

```json
[{ "uuid": "ca-1", "name": "Calcul", "slug": "calcul", "imageUrl": null, "sectionName": "Résolution de problèmes",
   "completedLessons": 2, "totalLessons": 8, "mistakesToReview": 4, "questionsToReview": 6 }]
```

- The subjects a student can open: the categories without sub-categories, and any other one that has its own lessons. Competencies are not listed and do not count as sub-categories here. Upper levels such as "Tage Mage" only group them: use `sectionName` (the parent, or `null`). Sorted by section, then by name.
- `uuid` works for `GET /lesson-path?categoryUuid=` and for a `TRAINING` session.
- `mistakesToReview`: how many questions the `MISTAKES` mode can draw. At 0, disable the button: starting would return `404`. A mistake disappears once the student answers it correctly.
- `questionsToReview`: questions already answered, right or wrong, whose review day has come. The `REVIEW` mode draws them. At 0, disable the button.
- `imageUrl` can be `null`: show a default picture.

**`GET /weekly-quizzes/current`**

```json
{ "uuid": "wq-1", "weekStart": "2026-12-21", "closesAt": "2026-12-28T00:00:00", "reviewAvailableAt": "2026-12-29T00:00:00",
  "durationMinutes": 40, "questionCount": 90, "myStatus": "NOT_STARTED", "startedAt": null, "sessionUuid": null }
```

- `404` when no exam is open: show "no exam this week". The questions only come with `POST /quiz-sessions`.
- `NOT_STARTED`: show "Commencer". Warn that the timer starts at once and that there is only one attempt.
- `IN_PROGRESS`: show "Reprendre", which sends the same `POST /quiz-sessions`. The time left is `startedAt` + `durationMinutes` - now: leaving the app does not stop the timer. The phone enforces it.
- `GRADING`, `GRADED`: show the result with `sessionUuid`.
- If the phone is offline at the end, keep the answers and send them later: they are accepted until `reviewAvailableAt`.

**`POST /lesson-path/lessons/{uuid}/complete`**: returns the lesson, like `GET /lesson-path/lessons/{uuid}`, with `status` `COMPLETED` and `xpEarned` (10). Sending it again is safe: same answer, no more XP. In both endpoints, `xpEarned` is what the lesson gave the student: 0 until it is completed, and for lessons completed before V9.

**`GET /student/profile`**

```json
{ "username": "Inès_600", "avatarUrl": null, "xp": 2340, "level": 3, "xpToNextLevel": 660,
  "streakDays": 5, "sessionsToday": 2, "studySeconds": 51600,
  "bestCategory": { "categoryUuid": "ca-7", "categoryName": "Calcul", "percentage": 82.35, "answeredQuestions": 17 },
  "mastery": [{ "categoryUuid": "ca-7", "categoryName": "Calcul", "percentage": 82.35, "answeredQuestions": 17 },
              { "categoryUuid": "ca-6", "categoryName": "Logique", "percentage": 71.43, "answeredQuestions": 14 }],
  "subscriptionType": "FREE",
  "notifications": { "dailyQuizReminder": true, "weeklyQuizOpening": true, "resultsAvailable": false } }
```

- `percentage`: among the questions the student has answered in the subject, those whose last answer was right. Correcting a mistake raises it.
- `mastery`: only subjects with at least one answer, best first. Empty for a new student.
- `mastery`: one row per subject. The questions of its competencies count for it.
- `bestCategory`: the best subject with at least 5 answered questions, otherwise `null`.
- `sessionsToday`: quizzes finished today, of any type. `studySeconds`: time spent on quizzes and mini-games since the beginning. Reading lessons is not timed.
- `streakDays`: same rule as `streak.days` in `GET /student/home`.
- `notifications`: the state of the three switches in Réglages. All on for a new student.

**`PUT /student/notifications`**

```json
{ "dailyQuizReminder": true, "weeklyQuizOpening": true, "resultsAvailable": false }
```

- Send the three values each time: they replace the saved ones, and come back in the answer. A missing one gives `400`.
- These choices decide which push notifications are sent.

**`PUT /student/devices`** `{ "token": "<Firebase token>", "platform": "ANDROID" }` (or `IOS`): `204`

- Call it after each sign-in, at each start of the app, and when Firebase gives the app a new token. Repeating it is safe.
- A phone belongs to the last student who signed in on it.
- **`DELETE /student/devices`** `{ "token": "..." }`: call it just before `POST /auth/logout`, while the student is still signed in.

**Notifications received**

| `type` | Sent | To | `targetUuid` |
|---|---|---|---|
| `DAILY_QUIZ_REMINDER` | every day from 18:00 | students who have not finished the daily quiz | the daily quiz |
| `WEEKLY_QUIZ_OPENING` | the day the exam opens, from 9:00 | students who have not started it | the exam |
| `RESULTS_AVAILABLE` | the day the review opens, from 9:00 | students whose exam is graded | their session: open `GET /quiz-sessions/{uuid}/review` |

- `type` and `targetUuid` are in the notification's `data`. Open the matching screen when it is tapped, and only open the app for an unknown `type`.
- The server checks every 15 minutes until 20:45, so a quiz published late or a restart is caught up. Nobody is notified twice.
- The hours are those of the server's time zone.

**`PATCH /users/me`** with a new `avatar`: the previous picture is deleted from Cloudinary, so always show the `avatarUrl` of the answer.

**`DELETE /users/me`** `{ "password": "..." }`

- `204`: the account, its results, XP, bookmarks and picture are deleted for good. Erase the tokens and the offline data on the phone, then show Connexion.
- A wrong password gives `401` with `businessErrorCode` 304, and deletes nothing. Do not treat it as an expired session.
- Afterwards every token of the account gives `401`. The email and username can be used again.
- Students only: `400` for staff.

**`GET /bookmarks?page=0&size=20`**: the student's saved questions, latest first.

```json
{ "content": [{ "uuid": "bk-1", "questionUuid": "qu-1", "questionText": "<p>Un article coûte 80 €…</p>",
                "categoryUuid": "ca-7", "categoryName": "Calcul" }],
  "totalElements": 7, "totalPages": 1, "number": 0, "size": 20, "last": true }
```

- `totalElements`: the number at the top of the screen. At most 100 per page: ask for the next page until `last` is `true`.
- `questionText` is HTML: display a shortened version. A question deleted by staff disappears from the list.
- `POST /bookmarks` `{ "questionUuid": "qu-1" }` returns the same fields as one item. Sending it twice is safe: it returns the existing bookmark.
- `DELETE /bookmarks/{uuid}`: `204`. A second time gives `404`: treat it as removed.
- "M'entraîner sur ces questions": `POST /quiz-sessions` with `TRAINING` and the `BOOKMARKS` mode. It only draws MCQ and true/false questions, never those of the current exam, so it can return `404` although the list is not empty.

**`POST /question-reports`** `{ "questionUuid": "qu-1", "reason": "WRONG_ANSWER", "comment": "..." }`: the flag button on an explanation or a corrected answer.

- `201` without a body. Sending it again replaces the student's report, so a retry is safe.
- `reason`: `WRONG_ANSWER`, `UNCLEAR`, `UNREADABLE`, `UNFAIR_GRADE` or `OTHER`. Show `UNFAIR_GRADE` for written answers only: `400` otherwise. `comment` is optional, 500 characters at most.
- `404`: the question is in none of the student's quizzes, or belongs to a weekly exam that cannot be reviewed yet.

**`GET /student/leaderboard?period=WEEK`** (`DAY`, `WEEK` by default, `MONTH`, `ALL`)

```json
{ "period": "WEEK",
  "top": [{ "rank": 1, "username": "Aïcha", "avatarUrl": null, "xp": 640, "me": false },
          { "rank": 2, "username": "Malo", "avatarUrl": null, "xp": 512, "me": false }],
  "me": { "rank": 17, "username": "Inès_600", "avatarUrl": null, "xp": 286, "xpToNextRank": 14 } }
```

- The XP earned in the period by the students of the same academy. `DAY` starts at midnight, `WEEK` on Monday, `MONTH` on the 1st. The XP of a quiz counts when the server receives it.
- `top`: the first 50 students with at least 1 XP. Students with the same XP share the same rank (1, 2, 2, 4). `me` is `true` on the student's own row.
- `me`: always there, even outside the top. `rank` is `null` without any XP in the period. `xpToNextRank` is the XP missing to reach the next student above, `null` for the first one and without a rank.
- Deleted, blocked and never activated accounts are not ranked. Only usernames are shown: never add emails or real names here.
- `/leaderboard-entries` is another, manual list for staff. The app does not use it.

**`GET /mini-games`**: the games of the student's academy, in display order. An empty list means none: hide the section.

```json
[{ "uuid": "mg-1", "name": "Logique éclair", "type": "SPEED_QUIZ", "durationSeconds": 120,
   "speedQuiz": { "categoryUuid": "ca-6", "categoryName": "Logique" }, "calculation": null },
 { "uuid": "mg-2", "name": "Calcul mental", "type": "CALCULATION", "durationSeconds": 60, "speedQuiz": null,
   "calculation": { "operations": ["ADDITION", "MULTIPLICATION"], "maxNumber": 20 } }]
```

- `type` chooses the screen; everything else is content. Ignore a type the app does not know, so that older versions keep working.
- `SPEED_QUIZ`: MCQ and true/false questions of the academy. Both `speedQuiz` fields are `null` when they come from every category. A game without any usable question is left out.
- `CALCULATION`: the phone invents the sums. `maxNumber` is the largest number a sum can contain.

**`GET /mini-games/{uuid}/questions`**, when a `SPEED_QUIZ` starts: up to 50 random questions, new ones at each call, in the same format as the `questions` of `POST /quiz-sessions`, with their `correction`. Sub-categories are included. Questions of the current exam are left out. `400` for the other types.

**`POST /mini-games/{uuid}/results`**, once at the end of a game.

```json
{ "clientResultId": "0b6f0c1e-5a55-4d1c-9c1e-3f1f5b1f7a10", "score": 12, "correct": 12, "total": 15,
  "durationSeconds": 60, "playedAt": "2026-12-28T10:36:20Z" }
```

```json
{ "gameUuid": "mg-2", "score": 12, "bestScore": 24, "newRecord": false }
```

- `clientResultId`: a random UUID created by the phone for each game. Keep it when sending the same game again: it is counted once, and the first version is kept.
- Offline: keep the results and send them later with their `playedAt`. Without it, or if it is in the future, the server uses the current time.
- `total`: the questions answered, right or wrong. `score`: calculated by the app, which can give bonus points.
- `400` for `correct` above `total`, a score without a right answer, `total` above 1000, a game longer than one hour, or a `clientResultId` already used for another game.
- `404` when the academy has withdrawn the game: drop the result.
- No XP: the score comes from the phone and can be faked. The answers do not count for "Mes erreurs" either.

**`GET /stats/mini-games`**

```json
{ "gamesPlayed": 12, "totalDurationSeconds": 720,
  "games": [{ "gameUuid": "mg-2", "name": "Calcul mental", "type": "CALCULATION",
              "gamesPlayed": 12, "bestScore": 24, "accuracyPercentage": 88.24 },
            { "gameUuid": "mg-1", "name": "Logique éclair", "type": "SPEED_QUIZ",
              "gamesPlayed": 0, "bestScore": null, "accuracyPercentage": null }] }
```

- Same games and order as `GET /mini-games`, plus a `SPEED_QUIZ` already played whose questions have since run out. Withdrawn games no longer count.
- `accuracyPercentage`: right answers out of all the answers given in this game.

### Managing the mini-games (staff)

Not used by the mobile app. `TENANT_ADMIN` and `COURSE_EDITOR` have the four `tenant.mini-game.*` permissions; tenant roles created by hand must be given them.

| Endpoint | Purpose |
|---|---|
| `GET /admin/mini-games` | every game of the tenant, in display order (not paged) |
| `GET /admin/mini-games/{uuid}` | one game |
| `POST /admin/mini-games` | add a game |
| `PATCH /admin/mini-games/{uuid}` | change a game: same body without `type` |
| `DELETE /admin/mini-games/{uuid}` | withdraw a game; its results stay in the database |

```json
{ "name": "Logique éclair", "type": "SPEED_QUIZ", "durationSeconds": 120, "displayOrder": 1,
  "speedQuiz": { "categoryUuid": "ca-6" } }
```

```json
{ "name": "Calcul mental", "type": "CALCULATION", "durationSeconds": 60,
  "calculation": { "operations": ["ADDITION", "MULTIPLICATION"], "maxNumber": 20 } }
```

- Each type needs its own settings, and refuses those of the other. `"speedQuiz": {}` takes the questions from every category.
- `durationSeconds`: 10 to 3600. `maxNumber`: 2 to 10000. `displayOrder` is optional: last when creating, unchanged when updating.
- `type` never changes, because the saved results belong to that kind of game. Create another game instead.
- A `SPEED_QUIZ` without any usable question is listed here, but students do not see it.

## 5. Database changes

| Table | Change | Used for |
|---|---|---|
| `quiz_session` | `status` (`IN_PROGRESS`, `GRADING`, `GRADED`), `lesson_id` and the `LESSON` type added (V7); `submitted_at` and client details added (V8) | whole quiz flow |
| `quiz_session_answers` | created with session, question, position (V7); answer text, time spent, correct, score, max score added (V8); AI feedback, failed attempts, next attempt, excluded added (V14). Rows are created at the start, so the server knows which questions it drew | correction, review |
| `quiz_session_answer_options` | added (V8): chosen options | MCQ with several right answers |
| `xp_events` | added (V8): student, amount, source, source uuid (unique together), date | leaderboard by period, streak, no double XP |
| `weekly_quiz` | `duration_minutes` added (V7); it closes 7 days after `week_start`, so no `closes_at` column | weekly exam |
| `mini_games` | added (V11): tenant, name, type, duration, order, category (`SPEED_QUIZ`), operations and largest number (`CALCULATION`) | each academy's games |
| `mini_game_results` | added (V10, V11): student, game, score, right answers, total, duration, date, client id (unique per student) | mini-game statistics |
| `students` | notification choices added (V12): daily test, exam opening, results | Réglages |
| `student_devices` | added (V13): student, Firebase token (unique), platform | sending notifications |
| `sent_notifications` | added (V13): student, type, target (unique together), date | never notifying twice |
| `question_reports` | added (V15): student, question, reason, comment, status, dates | reported questions |
| `question` | `explanation` from `VARCHAR(512)` to `TEXT` | step-by-step corrections |

`user_question_stats` is updated by each submission: "Mes erreurs" and the mastery bars depend on it.

XP rules, from the MVP spec: 2 per correct answer, +10 for the daily test, +50 for the weekly exam, level = `floor(xp / 1000) + 1`. An empty submission earns no bonus. Completing a lesson earns 10, once per lesson; its exercises earn 2 per correct answer.

## 6. Build order

1. **Quiz core:** the tables `quiz_session_answers` and `xp_events`, start, submission, result, review. Everything else depends on it.
2. **Daily test and home:** `/student/home`, streak.
3. **Lessons and training:** `/student/categories`, the three training modes, XP for lessons.
4. **Weekly exam:** `/weekly-quizzes/current`, timer, offline sending.
5. **Profile and leaderboard.**
6. **Mini-games, notifications, account deletion.** Do account deletion before the store release: Apple and Google both require it for apps that let people create accounts.

The app can already be built for access, the lesson path and lesson reading, because those endpoints exist.

**Written answers:** `EXACT_MATCH` and `KEYWORD_MATCH` are graded immediately by the server. `RUBRIC`, `AI` and `SEMANTIC_SIMILARITY` are graded by Mistral in the background, criterion by criterion; the server calculates the points. `SEMANTIC_SIMILARITY` ignores its threshold. The AI does not see images.

**Formulas:** question and lesson texts are HTML with LaTeX. Choose a mobile component that displays both, and test it early with real questions.

## 7. Decisions for you

1. **Time limit when offline.** Currently: the phone enforces the 40 minutes, and the server accepts submissions up to 24 hours after closing (`WeeklyQuiz.submissionDeadline`).
2. **Exam scoring.** The mockup shows a percentage. A score out of 600 needs its own calculation rule.
3. **Guest mode.** It is on your slide, but I left it out: guests have no account, so XP, streaks and results have nowhere to go.
4. **Subscription.** `SubscriptionType` only contains `FREE`, so the app shows "Gratuit" with no purchase screen. Payments are a separate project.
5. **Academy colours.** A second academy needs its own colour. Adding `primary_color` to `tenants` would be enough.
