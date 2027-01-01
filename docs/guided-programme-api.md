# Guided programme: features and endpoints to add

Mockups: https://claude.ai/artifact/681HtsbneMe66rpw2F7SFh (green = exists, purple = changes, orange = new).

**The backend of all 6 groups is built.** So are its back office pages (groups 1, 2 and 6). The student screens are left to the mobile app. It adds to `mobile-app-api.md`. All paths start with `/api/v1`.
Total: **11 new endpoints and 8 to change**, in 6 groups built one at a time.

## 1. Features, in build order

| # | Group | What it brings | New | Changed |
|---|---|---|---|---|
| 1 | Report a question (**built**) | Students report a wrong or unclear question; staff fix it | 3 | 0 |
| 2 | Competencies (**built**) | Subjects split into competencies; each student's level in each one | 2 | 6 |
| 3 | Goal and official score (**built**) | Exam date, target, daily time; the real score afterwards | 3 | 1 |
| 4 | Starting test (**built**) | Finds the weak subjects on day one | 0 | 3 |
| 5 | Programme of the day (**built**) | Tells each student what to do today | 1 | 2 |
| 6 | Student follow-up (**built**) | Shows staff who has stopped or is falling behind | 2 | 0 |

`GET /student/home`, `POST /quiz-sessions` and the quiz result change in several groups, so the last column adds up to more than 8.

## 2. New endpoints

| Endpoint | For | Screen | Group |
|---|---|---|---|
| `POST /question-reports` | student | Popup : signaler un problème | 1 |
| `GET /admin/question-reports?status=` | staff | Question reports | 1 |
| `PATCH /admin/question-reports/{questionUuid}` | staff | Question reports | 1 |
| `GET /student/competencies` | student | Mes compétences | 2 |
| `PATCH /questions/category` | staff | Questions by competency | 2 |
| `GET /student/goal` | student | Mon objectif | 3 |
| `PUT /student/goal` | student | Mon objectif | 3 |
| `POST /student/official-scores` | student | Popup : score officiel | 3 |
| `GET /student/programme/today` | student | Programme du jour | 5 |
| `GET /admin/student-follow-up?status=` | staff | Student follow-up | 6 |
| `GET /admin/students/{uuid}/progress` | staff | Student follow-up, right panel | 6 |

## 3. Endpoints that change

| Endpoint | Change | Group |
|---|---|---|
| `POST`, `PATCH`, `GET /categories` (3) | `competency`: true or false. The list also gives the number of questions | 2 |
| `GET /student/categories` | leaves the competencies out, adds `questionsToReview` | 2 |
| `GET /student/profile` | `mastery` and `bestCategory` stay per subject | 2 |
| `GET /quiz-sessions/{uuid}/result` | `byCategory` stays per subject (2); accepts the starting test (4) | 2, 4 |
| `GET /student/home` | `goal`, `officialScoreDue` (3), `diagnosticStatus` (4), `programme` (5) | 3, 4, 5 |
| `POST /quiz-sessions` | `DIAGNOSTIC` type (4), `REVIEW` mode and `programmeItemUuid` (5) | 4, 5 |

**Why group 2 touches so many:** `GET /student/categories` only lists categories without sub-categories. If you add "Pourcentages" under "Calcul" today, "Calcul" is replaced by its competencies in the app (unless it has its own lessons), and the profile and results split the same way. The `competency` flag prevents this. **Built:** create them with `competency` set to true.

## 4. Requests and responses

**`POST /question-reports`**

```json
{ "questionUuid": "qu-1", "reason": "WRONG_ANSWER", "comment": "La condition (2) ne suffit pas seule." }
```

- `reason`: `WRONG_ANSWER`, `UNCLEAR`, `UNREADABLE`, `UNFAIR_GRADE` (written answers only, otherwise `400`) or `OTHER`. `comment` is optional, 500 characters at most.
- `201` without a body. One open report per student and question: sending it again replaces the first. After staff close it, the student can report the question again.
- Only for a question from one of the student's own quizzes, even before they submit it. Otherwise `404`. A weekly exam question gives `404` until the exam can be reviewed, so that its answers stay secret.

**`GET /admin/question-reports?status=OPEN`**: one row per question, the most reported first, paged.

```json
{ "content": [{ "questionUuid": "qu-1", "questionText": "<p>...</p>", "categoryUuid": "ca-2", "categoryName": "Conditions minimales",
                "reportCount": 4, "mainReason": "WRONG_ANSWER", "lastReportedAt": "2026-12-31T10:00:00",
                "studentsAnswered": 61, "studentsCorrect": 23,
                "reports": [{ "username": "Inès_600", "reason": "WRONG_ANSWER", "comment": "...", "reportedAt": "..." }] }] }
```

- `status`: `OPEN` by default, `RESOLVED` or `REJECTED` for the history. The counts only cover the reports in that status. Deleted questions are left out.
- `studentsCorrect`: students whose last answer was right, out of `studentsAnswered`.
- Permission: `tenant.question-report.read`, given to `TENANT_ADMIN` and `QUESTION_EDITOR`.

**`PATCH /admin/question-reports/{questionUuid}`** `{ "status": "RESOLVED" }` (or `REJECTED`): closes every open report of the question. `204`, even if a colleague has just closed them. Permission: `tenant.question-report.update`, same roles.

**`GET /student/competencies`**

```json
[{ "categoryUuid": "ca-2", "categoryName": "Conditions minimales",
   "competencies": [{ "uuid": "ca-21", "name": "Parité et divisibilité", "status": "TO_WORK", "percentage": 35.00, "answeredQuestions": 17 },
                    { "uuid": "ca-23", "name": "Géométrie", "status": "UNKNOWN", "percentage": null, "answeredQuestions": 2 }] }]
```

- `percentage`: same rule as the profile, the questions whose last answer was right.
- `status`: `UNKNOWN` under 5 answered questions, `TO_WORK` under 50 %, `CONSOLIDATE` under 80 %, then `MASTERED`.
- Subjects by name; in each one, the weakest competency first and the `UNKNOWN` ones last. Competencies without any question are left out.
- Permission: `tenant.session.read`, which students already have.
- To train on one: `POST /quiz-sessions` with `TRAINING` and its `uuid` as `categoryUuid`. This already works.

**`PATCH /questions/category`** `{ "questionUuids": ["qu-1", "qu-2"], "categoryUuid": "ca-11" }`: 100 questions at most, all or none. `204` without a body. Permission: `tenant.question.update`.

**`POST` and `PATCH /categories`**: `competency` is a form field. Missing means false when creating, and unchanged when editing.

- A competency needs a parent, which cannot be a competency. It cannot have sub-categories or lessons.
- A subject with competencies, or a competency with questions, cannot be deleted. Move the questions first.
- `questionCount` only counts the category's own questions, not those of its sub-categories.
- New filter: `GET /categories?parentUuid=` lists the sub-categories of a subject.

**`GET` and `PUT /student/goal`**

```json
{ "examDate": "2027-03-20", "targetScore": 400, "dailyMinutes": 45, "previousScore": null }
```

- `dailyMinutes`: 15, 30, 45 or 60, required. The rest can be `null`. Scores go from 0 to 600.
- `GET` gives `404` before the first `PUT`.
- `PUT` replaces the whole goal: a missing field is erased. It returns the saved goal.
- `examDate` cannot be in the past, unless it is the date already saved: the rest can still be edited after the exam.
- No permission needed, like `/student/notifications`. The same goes for the official scores.

**`POST /student/official-scores`** `{ "examDate": "2027-03-20", "score": 412 }`: one score per date; sending it again corrects it. `201` without a body. The date cannot be in the future, and the score goes from 0 to 600.

**`GET /student/programme/today`**

```json
{ "date": "2026-12-31", "daysLeft": 38, "targetScore": 400, "remainingMinutes": 32,
  "items": [{ "uuid": "pi-1", "type": "REVIEW", "title": null, "questionCount": 5, "minutes": 7, "reason": "DUE", "targetUuid": null, "done": true },
            { "uuid": "pi-2", "type": "COMPETENCY", "title": "Parité et divisibilité", "questionCount": 10, "minutes": 13, "reason": "WEAKEST", "targetUuid": "ca-21", "done": false },
            { "uuid": "pi-3", "type": "LESSON", "title": "Variations en pourcentage", "questionCount": null, "minutes": 6, "reason": null, "targetUuid": "ls-1", "done": false },
            { "uuid": "pi-4", "type": "DAILY_QUIZ", "title": null, "questionCount": 10, "minutes": 13, "reason": null, "targetUuid": null, "done": false }] }
```

- Created at the first call of the day, here or in `GET /student/home`. Without a goal: 30 minutes.
- Until a step is started, a new daily time or the end of the starting test creates it again, with new `uuid`s. After that it no longer changes. `items` can be empty.
- Minutes: 80 seconds per question, the pace of the real exam. A step may go over the daily time by 5 minutes at most, except the first one.
- Permission: `tenant.session.read`, like Accueil.
- Rules, in this order, until the student's daily time is used:
  1. `REVIEW`: up to 10 questions whose `next_review_at` has passed.
  2. `COMPETENCY`: 5 to 10 questions on the lowest percentage. A competency needs 5 answers to be chosen. Until a subject has one like that, the subject itself is compared, so a new student gets the weakest subject of the starting test. Without any answer, this step is left out.
  3. `LESSON`: the next available lesson, as on Accueil.
  4. `DAILY_QUIZ`: the daily test, if there is one.
- Steps 1 and 2 start with `POST /quiz-sessions` `{ "sessionType": "TRAINING", "programmeItemUuid": "pi-2" }` and are done when it is submitted. The lesson and the daily test tick themselves.
- Starting a step again returns the same session. `404` for a step of another day, or when nothing is left to review. `REVIEW` is also done when the student has reviewed everything in another training.
- A step whose lesson, daily test or competency is deleted leaves the programme, unless it is done.

**`POST /quiz-sessions`** `{ "sessionType": "DIAGNOSTIC" }`

- 4 multiple-choice or true/false questions per subject, one subject after the other. A subject with fewer questions gives what it has. With more than 15 subjects, each one gets fewer: 60 questions at most.
- Questions of an exam that is not over are left out.
- `correction` is `null`: the answers come after submission, in `GET .../review`.
- Once per student. Calling it again always returns the same session, even after the end. `404` when no question is available.
- XP: 2 per right answer, without a bonus. The answers count in the statistics, so the profile and the competencies start with them.
- No score out of 600: predicting one needs official scores first.

**`GET /student/home`**, new fields

```json
{ "goal": { "examDate": "2027-03-20", "daysLeft": 38 }, "diagnosticStatus": "GRADED", "officialScoreDue": false,
  "programme": { "totalItems": 4, "doneItems": 1, "remainingMinutes": 32 } }
```

- `goal: null`: open "Mon objectif". `officialScoreDue`: true from the day after the exam, until a score is given. `diagnosticStatus`: `NOT_STARTED`, `IN_PROGRESS` or `GRADED`; `null` when no question is available. Any score saved since the exam date counts, in case the student took it on another day.
- `daysLeft`: 0 on the day of the exam and after it. `examDate` and `daysLeft` are `null` when the goal has no date.

**`GET /admin/student-follow-up?status=INACTIVE&page=0`**

```json
{ "summary": { "INACTIVE": 4, "BEHIND": 6, "ON_TRACK": 17, "NO_GOAL": 3 },
  "students": { "content": [{ "uuid": "us-1", "username": "Jeanne", "email": "jeanne@exemple.fr", "status": "INACTIVE",
                              "examDate": "2027-01-12", "daysLeft": 12, "lastActivityAt": "2026-12-25T18:00:00", "programmeDaysDone": 0, "officialScore": null }] } }
```

- `INACTIVE`: no activity for 3 days. `NO_GOAL`: active, but no goal. `BEHIND`: programme finished on fewer than 3 of the last 7 days. Otherwise `ON_TRACK`. The first rule that fits wins.
- Activity: the last quiz submitted or lesson completed, by calendar day. Registration counts too, so a new student has 3 days before being `INACTIVE`. Mini-games do not count.
- `BEHIND` needs 7 days since the student's first programme. The last 7 days include today, and a day only counts when every step was done.
- Order: `INACTIVE`, `BEHIND`, `ON_TRACK`, `NO_GOAL`, and those not seen for the longest time first. `status` is optional, and `summary` always counts everyone. Blocked accounts and those never activated are left out.
- After their exam, `daysLeft` stays at 0 and students usually become `INACTIVE`: `examDate` tells them apart.
- `officialScore`: the score of the latest exam, or `null`.
- Permission for both endpoints: `tenant.student-progress.read`, given to `TENANT_ADMIN`.

**`GET /admin/students/{uuid}/progress`**: goal, official scores, mastery per subject, the 5 weakest competencies and the last 10 quizzes.

```json
{ "uuid": "us-1", "username": "Jeanne", "email": "jeanne@exemple.fr",
  "goal": { "examDate": "2027-01-12", "targetScore": 380, "dailyMinutes": 30, "previousScore": 290 },
  "officialScores": [{ "examDate": "2026-10-10", "score": 290 }],
  "mastery": [{ "categoryUuid": "ca-1", "categoryName": "Calcul", "percentage": 72.00, "answeredQuestions": 50 }],
  "weakestCompetencies": [{ "categoryUuid": "ca-21", "categoryName": "Parité et divisibilité", "percentage": 28.00, "answeredQuestions": 18 }],
  "recentQuizzes": [{ "sessionUuid": "qs-9", "sessionType": "TRAINING", "label": "Logique", "questionCount": 15,
                      "status": "GRADED", "scorePercentage": 80, "completedAt": "2026-12-25T18:00:00" }] }
```

- `goal` is `null` before the student saves one. A competency needs 5 answers to be listed. `404` for a student of another academy.

## 5. Database

| Table | Change | Group |
|---|---|---|
| `question_reports` | new: student, question, reason, comment, status, dates | 1 |
| `category` | `competency` added (`V16`) | 2 |
| `student_goals` | new: student (unique), exam date, target, daily minutes, previous score | 3 |
| `official_scores` | new: student and exam date (unique together), score | 3 |
| `quiz_session` | `DIAGNOSTIC` added to `session_type` | 4 |
| `daily_programmes`, `daily_programme_items` | new: student and date (unique together), then the steps | 5 |

New permissions: `tenant.question-report.create` (students), `tenant.question-report.read` and `tenant.question-report.update` (staff) exist; so does `tenant.student-progress.read` (`TENANT_ADMIN`). Account deletion must also erase the new student tables.

## 6. Not now

- **Observed difficulty and Item Response Theory:** the answers are already saved. Calculate them when questions have enough answers.
- **Estimated score out of 600:** needs official scores to compare with.
- **Charts for educators:** the follow-up list is enough for a first group.
- **Several competencies per question:** one is simpler, and enough to start.
