# LearnCore test kit

Runs LearnCore on your own computer. MailDev catches all emails, so nothing is sent to real addresses.

## You need

- Docker Desktop, running
- Java 21 (`java -version` must show 21)

## Folder contents

```
test-kit/
  docker-compose.yml
  config/application-prod.yml
  learncore-0.0.1-SNAPSHOT.jar
```

## Start

Run these commands in this folder:

```
docker compose up -d --wait
java -jar learncore-0.0.1-SNAPSHOT.jar --spring.profiles.active=prod
```

The first start creates the database tables. The app is ready when the console shows `Data seeding complete`.

| What | Address |
|---|---|
| App (administrator login) | http://localhost:8080/auth/superadminlogin |
| Emails sent by the app | http://localhost:21080 |
| API documentation | http://localhost:8080/swagger-ui.html |

The administrator's email and password are under `super-admin` in `config/application-prod.yml`.

## Check that emails work

The web pages for registration, activation and forgotten passwords are not finished, so use the API documentation page:

1. Open http://localhost:8080/swagger-ui.html and choose **Prod ENV** in the "Servers" list.
2. Open `POST /auth/register`, click "Try it out", set `X-Tenant-Slug` to `objectif600` and fill in a test student.
3. Open http://localhost:21080: the activation email is there with a 6-digit code.
4. Send the student's `email` and that code as `token` with `POST /auth/activate-account`. The student can now log in with `POST /auth/login`.

`POST /auth/forgot-password` also sends an email. The buttons inside the emails do not open a working page yet: use the codes.

## Stop

- App: `Ctrl+C`
- MailDev and MySQL: `docker compose down` (add `-v` to also erase the test database)

MailDev forgets its emails when it restarts.

## Problems

- **`UnsupportedClassVersionError`**: `java` is older than 21. Start the jar with the full path of a Java 21 `java.exe`.
- **`port is already allocated`**: another program uses 21025, 21080 or 23306. Change the number after `127.0.0.1:` in `docker-compose.yml`. For 21025 or 23306, also change it in `config/application-prod.yml`.
- **Port 8080 already in use**: stop the other program. Links in emails point to 8080.
- **Image uploads fail**: expected, as the Cloudinary values are placeholders.
