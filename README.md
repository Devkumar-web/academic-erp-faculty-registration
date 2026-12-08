# Academic ERP · Faculty Registration

**CSE513B Enterprise Software Development | Section 3.1 | Dev Kumar · MT2026020**

An administrator signs in with Google, enters faculty details, uploads a portrait and chooses compatible courses. On success the registry returns a database-issued employee ID. A second Google account demonstrates the Normal User role and can browse the same course catalogue.

An Admin returning to **Registered faculty** can see earlier registrations, assigned courses and stored photographs. The Normal User account has read-only access to the catalogue.

[Open the live application](https://faculty-registry.onrender.com) · [GitHub repository](https://github.com/Devkumar-web/academic-erp-faculty-registration)

## Reports

- [Full project report](docs/Project_Report_Dev_Kumar_MT2026020.pdf) — the LMS submission, including application screenshots, API responses and the database appendix.
- [Database design report](docs/Database_Report_Dev_Kumar_MT2026020.pdf) — the standalone copy of that appendix, with the conceptual UML, relational schema and create, alter and insert scripts.

## Run locally on Arch Linux

Install Docker Engine and Compose if needed, then start Docker. The images supply Node.js, Java and PostgreSQL.

```sh
sudo pacman -S --needed docker docker-compose
sudo systemctl start docker
```

Open the folder containing `compose.yaml`. If your account needs elevated permissions to use Docker, prefix the Docker commands below with `sudo`.

1. Open [Google Cloud Console](https://console.cloud.google.com/) and create or select a project. Open **Google Auth Platform**. Under **Branding**, enter an application name, support email and contact email. Under **Audience**, choose **External** for personal Gmail accounts, keep the app in Testing and add both demo emails as test users. If your institution uses an Internal app, both accounts must belong to that organization.
2. Under **Data Access**, select the basic OpenID, email and profile scopes if the console asks. Under **Clients → Create client**, select **Web application**. Name it Faculty Registry. Under **Authorized redirect URIs**, enter exactly `http://localhost:3000/login/oauth2/code/google`. This is a server-side OAuth client. The callback must be added to redirect URIs.
3. Copy `.env.example` to `.env` in the project root. On macOS or Linux use `cp .env.example .env`. On Windows PowerShell use `Copy-Item .env.example .env`. Open `.env` in an editor and set the four values below. Keep this local file private.
4. Run `docker compose up --build -d`. The first build downloads several images and dependencies. Run `docker compose ps` and `docker compose logs -f web` to see startup. Flyway creates five domain tables and seeds three departments and six courses. Press Ctrl+C to leave the log viewer.
5. Open [the registry](http://localhost:3000) and select **Sign in with Google**. Use your admin email first. Open a private browser window and use your different normal email there.
6. To stop the application, run `docker compose down`. The named PostgreSQL and photograph volumes survive this command. Start it again with `docker compose up -d`.

| Setting in .env | Value to enter |
| --- | --- |
| `DB_PASSWORD` | A new random database password. A long alphanumeric value avoids shell interpolation. Set it before the first database start. |
| `GOOGLE_CLIENT_ID` | The Web application client ID from Google Cloud. |
| `GOOGLE_CLIENT_SECRET` | The corresponding client secret. Store it only in the server environment. |
| `ADMIN_EMAIL` | Exact verified Google email for the administrator. A different verified account receives the Normal User role. |

If switching Google accounts is difficult, use separate browser profiles or a private window. Application sign-out ends the registry session. Google may still remember the account.

## Connections

| From | To | How it connects |
| --- | --- | --- |
| Browser | Spring Boot | Local entry point `http://localhost:3000`. Docker forwards to Tomcat on 8080. Spring serves the compiled React app. |
| React | REST API | Relative `/api/...` URLs on the same origin. Session cookie identifies the user. React retrieves a CSRF token and sends its header on POST and logout. |
| Spring Security | Google | Browser starts at `/oauth2/authorization/google`. Google returns the code and state to `/login/oauth2/code/google`. Spring exchanges the code server-side and validates the ID token. Only a verified email can receive a role. |
| Spring Boot | PostgreSQL | JDBC uses host `db`, port 5432, database `faculty`, user `faculty` and `DB_PASSWORD` inside Compose. The database port stays on the internal network. |
| Spring Boot | Photo volume | Decodes and re-encodes JPEG/PNG under `/var/data/photos`. PostgreSQL stores a generated filename. The Admin-only photo endpoint reads that file. |
| GitHub | Render | The free web service builds the Dockerfile. Configure its database and private photo bucket using the Supabase settings in the deployment guide. |

## Demo in five minutes

1. Sign in as Admin, open **Registration**, and enter a fictitious faculty member, e.g. Ananya Rao, Assistant Professor, Computer Science, with a new email. Use a JPEG/PNG portrait you have permission to upload (≤2 MiB and ≤4096 pixels per side).
2. Select **CS501 Database Systems**. Reopen the dropdown. **MA501** shares Monday 09:00–10:00. **CS503** overlaps Wednesday 09:30–10:00. Both show the conflicting course. Select **CS504 Distributed Systems**, which starts exactly when CS501 ends on Monday.
3. Submit and note the employee ID, portrait and course codes on the receipt. Use **Register another faculty member** and try the same email with different capitalization. The server returns 409 and the draft stays on screen.
4. Sign out and sign back in as Admin. Open **Registered faculty** and locate the saved employee ID. Then sign in as the second Google account. It can view the catalogue. Registration is restricted by Spring Security. The automated HTTP test also checks that a direct Normal User POST with a valid CSRF token receives 403.
5. Show stored data with `docker compose exec db psql -U faculty -d faculty`, then run the query below. Exit using `\q`.

```sql
SELECT e.employee_id, e.first_name, e.email, d.name AS department,
       e.photograph_path, c.course_code
FROM employees e
JOIN departments d ON d.department_id = e.department
JOIN faculty_courses f ON f.faculty = e.employee_id
JOIN courses c ON c.course_id = f.course_id
ORDER BY e.employee_id, c.course_code;
```

## API

| Request | Access | Result |
| --- | --- | --- |
| `GET /api/session` | Any visitor | Role, email and CSRF details |
| `GET /api/catalog` | Signed-in user | Departments, courses and meeting times |
| `GET /api/faculty` | Admin | Previously registered employees and assignments |
| `POST /api/faculty` | Admin | Accepts multipart JSON `details` and image `photo`. Returns 201 with the employee ID and assigned course codes. |
| `GET /api/faculty/{id}/photo` | Admin | Saved portrait |
| `POST /logout` | Session with CSRF token | Ends the session (204) |

## Free managed deployment

Follow the [Render Free and Supabase Free setup](deploy/RENDER_FREE.md). Render deploys the Docker web service from GitHub. Supabase provides PostgreSQL and a private photograph bucket. In production, employee rows live in the Supabase `faculty_registry` schema and image files in the private `faculty-photos` bucket. Both survive a Render redeploy. The local Compose database and its volumes are separate from production.

## Troubleshooting

| Symptom | What to check |
| --- | --- |
| Google reports redirect_uri_mismatch | Compare the complete callback shown by Google with the authorized redirect URI, including scheme, hostname, port and trailing path. Deployed callbacks must use HTTPS. |
| Google denies access in Testing | Add both actual demo emails as test users in Google Auth Platform → Audience. |
| Admin sees the catalogue only | Check the email in the page header against `ADMIN_EMAIL`. Recreate the web container with `docker compose up -d web` after changing the setting, then sign out and back in. |
| Upload rejected | Use a decodable JPEG or PNG within both size and dimension limits. |
| Record rejected with 409 | Course overlaps and duplicate faculty emails return a descriptive error. Correct the draft and submit. |
| Session expires or POST returns 403 | Refresh and sign in again to obtain a fresh session and CSRF token. |
| Database password fails after changing .env | PostgreSQL keeps the initial password in its volume. Restore the original value or deliberately rotate the database role password, then update the app. |
| Web service unhealthy | Check app logs for database connectivity and Flyway errors. Check disk mount and write permission for the app user (UID 10001). |

## Tests and development

- Frontend requires Node 22 or newer. Run `cd frontend`, `npm ci`, `npm test` and `npm run build`.
- Backend requires JDK 21 and Maven 3.9+. From `backend/`, `mvn test` runs the role-policy and remote photo storage tests. `mvn package` packages the React build from `../frontend/dist` into the Spring Boot JAR.
- To reproduce integration tests, provision a **disposable PostgreSQL 16 database**. For example, run `docker run -d --name faculty-verification -e POSTGRES_DB=faculty_test -e POSTGRES_USER=faculty -e POSTGRES_PASSWORD=test_only -p 127.0.0.1:55432:5432 postgres:16-alpine`. Wait for `docker exec faculty-verification pg_isready -U faculty`. From the project root on macOS/Linux run `DB_NAME=faculty_test DB_USER=faculty DB_PASSWORD=test_only DB_PORT=55432 mvn -f backend/pom.xml -Dtest=RoleTest,RemotePhotoStoreTest,RegistrationIT test`. On PowerShell, set those four values with `$env:DB_NAME="faculty_test"` etc., then run `mvn -f backend/pom.xml "-Dtest=RoleTest,RemotePhotoStoreTest,RegistrationIT" test`. MockMvc supplies test principals and CSRF tokens. The database and photo writes are real. Tests insert synthetic employees into the test database.
- For live UI development, run the backend on localhost:8080 with the database and Google settings exported in its environment. In `frontend/` run `npm run dev` and add the development callback `http://localhost:5173/login/oauth2/code/google` to the Google Web client. Vite proxies API and login requests to Spring.
- Course content resides in the Flyway seed migration. Add a **new** V4 migration for changes to an installed database. Use the change-impact table in the report to trace edits through UI, service, SQL and tests.

## Project layout

```text
frontend/src/                 React form, catalogue and schedule rule
frontend/public/assets/       Original campus illustration
backend/src/main/java/        Security, REST controller, service, JDBC and photo storage
backend/src/main/resources/   Application properties and Flyway SQL
backend/src/test/java/        Role and registration tests
docs/                         Project report, source and diagrams
Dockerfile                    Builds React and Spring into one deployable image
compose.yaml                  Local application, database and persistent volumes
render.yaml                   Free Render web service with external database and storage
```
