# Seeded logins (development only)

Created by `config/DataSeeder.java` when `meridian.seed.enabled=true` — the default in the `dev`
profile. With seeding off (any real deployment) **none of these accounts exist**.

| Role | Email (the `identifier` field) | Staff / Student no. | Password |
| --- | --- | --- | --- |
| ADMIN | `admin@meridian.test` | `ADM/001` · staff `STF/001` | `Password@123` |
| IT_SUPPORT | `itsupport@meridian.test` | `ITS/001` · staff `STF/002` | `Password@123` |
| TEACHER | `teacher@meridian.test` | `TCH/001` · staff `STF/003` | `Password@123` |
| STUDENT | `student1@meridian.test` | `STU/2026/001` | `Password@123` |
| STUDENT | `student2@meridian.test` | `STU/2026/002` | `Password@123` |
| STUDENT | `student3@meridian.test` | `STU/2026/003` | `Password@123` |

Those six are the ones worth remembering. The seeder also creates a **whole school** around them:

| | Count | How to reach one |
| --- | --- | --- |
| Teachers | 84 | `teacher2@meridian.test` … `teacher84@meridian.test`, codes `TCH/002` … `TCH/084` |
| Students | 1,248 | `student4@meridian.test` … `student1248@meridian.test`, codes `STU/2026/0004` … `STU/2026/1248` |
| Staff rows | 86 | admin + IT support + 84 teachers, `STF/001` … `STF/086` |
| Classes | 36 | `JSS1 A` … `SS3 F`, six arms per level |
| Sessions | 6 | `2021/2022` … `2026/2027`, only the last one current |
| Enrolments | 4,343 | each student enrolled in every session they were at the school, so the trend chart rises 204 → 1,248 |
| Subjects | 12 | `MTH101`, `ENG101`, `BSC101`, `SOS101`, `CIV101`, `CSC101`, `PHY101`, `CHM101`, `BIO101`, `ECO101`, `GOV101`, `LIT101` |
| Fee payments | 1,020 | one receipt each for 85% of the school, `RCPT-2026-00001` … |
| Result sheets | 9 | SS3 A (`RES-SS3A-001…006`) and SS1 B (`RES-SS1B-007…009`), every status: 4 approved, 3 pending, 1 rejected, 1 draft |
| Scores | 306 | every student in those two classes, CA out of 40, exam out of 60, grade from the scale |
| Term reports | 68 | average, class position and class size computed for both classes, so the report card PDF works |
| Attendance | 103 | today, for SS3 A, SS1 B and JSS2 C |
| Leave requests | 11 | 2 approved covering today, 5 pending, rest decided |
| Prefect posts | 26 | 13 standard posts for each school section, with sample holders |
| Announcements | 5 | mixed audiences |
| Activity entries | 12 | backdated 10 minutes to 6 days, so the timeline shows a spread |

**Every account in the table above — all 1,334 of them — uses `Password@123`.** The seeder hashes it
with BCrypt **once** and reuses the hash; hashing it per account would add almost two minutes to
startup. If you want to see paging, search and sorting with real volume, that is what the numbers are
for: `/students?page=3&limit=20` is page 3 of 63.

Names, for matching rows in the UI:

| Email | Full name | Notes |
| --- | --- | --- |
| `admin@meridian.test` | Adaeze Obi | in the Sciences department |
| `teacher@meridian.test` | Chinedu Bello | owns the seeded teaching assignment, so result sheets and marks work |
| `student1@meridian.test` | Amaka Nwosu | SS2 A — has scores and attendance |
| `student2@meridian.test` | Tunde Salami | SS2 A |
| `student3@meridian.test` | Grace Eze | JSS1 A |

## Logging in

`identifier` accepts either the email or the `ADM/001`-style number.

```bash
curl -X POST http://localhost:8080/api/meridian/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"identifier":"admin@meridian.test","password":"Password@123"}'
```

```json
{
  "accessToken": "eyJhbGciOiJIUzUxMiJ9…",
  "refreshToken": "szQsdHp0z0Dca…",
  "tokenType": "Bearer",
  "expiresInMinutes": 30,
  "refreshExpiresInMinutes": 20160,
  "user": {
    "id": 1,
    "identifier": "ADM/001",
    "email": "admin@meridian.test",
    "fullName": "Adaeze Obi",
    "role": "ADMIN",
    "active": true
  }
}
```

Use it on every other call:

```bash
curl http://localhost:8080/api/meridian/students -H "Authorization: Bearer $ACCESS_TOKEN"
```

In the frontend, this is the login field rename to watch: the response carries **`accessToken`**, and
you store it under the `token` key your `axiosInstance` already reads, plus `refreshToken` separately.

## Things worth knowing

- **The password is the same for everyone** and is printed in the startup log, on purpose — it is
  seed data, not a secret. Change it before anything resembling a real deployment.
- **Changing it works without a mail server**: `POST /api/meridian/auth/forgot-password
  {"email":"admin@meridian.test"}` answers `202` and, while `meridian.auth.expose-reset-token` is on,
  also returns `resetToken` and `resetLink`; post either to `POST /api/meridian/auth/reset-password`
  with `{"token":"…","newPassword":"…"}`. A reset revokes every session of that account.
- **Access tokens last 30 minutes**, refresh tokens 14 days and rotate on every use — replaying a
  spent refresh token revokes all sessions of the account (that is deliberate, it reads as theft).
- **`itsupport@meridian.test` is the IT_SUPPORT login** — the role passes the admin-only checks on
  images and audit logs; use it to prove that a non-admin with those rights can still be locked out of
  approvals.
- **The three documented students are created first**, so their ids are 1, 2 and 3. That matters to
  `scripts/smoke-test.sh` and `ResultsWorkflowTest`, which score student ids 1 and 2 by hand.
- **Result sheets are seeded for SS3 A and SS1 B only, never SS2 A.** `student1` is in SS2 A; keeping
  her class sheet-free is what lets the workflow test assert "the student sees exactly one approved
  subject" after it approves one.
- Effective permissions, briefly: **ADMIN** everything (approve result sheets, settings, modules,
  logo, audit logs, set anyone's photo); **TEACHER** their own assignments, marks, submission,
  attendance; **STUDENT** their own results, report card, attendance and timetable, read-only.
