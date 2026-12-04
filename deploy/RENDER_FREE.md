# Deploy with Render Free and Supabase Free

Render serves the React site and Spring Boot API together. Supabase keeps the PostgreSQL data and the uploaded portraits separately from the web server. Your laptop can be turned off. Use the updated code and root render.yaml from this version. Set up a fresh Render service for this blueprint if you previously created any paid Render resources. Existing paid resources are billed separately.

1. In [Supabase](https://supabase.com/dashboard), create a **Free** organization/project and save the new database password. In **Storage → New bucket**, name it exactly `faculty-photos` and leave the bucket **private**. Under project settings find the project URL and **API Keys → Legacy API Keys → service_role**. This integration uses the legacy service_role JWT. Keep this powerful key only on the server.
2. Click **Connect → Session pooler**. Copy its host, port (5432), database (postgres) and full username (usually postgres.PROJECT_REF). The session pooler supports IPv4 and Flyway. Spring creates the tables in a dedicated faculty_registry schema at startup. Leave that schema outside the Supabase Data API's exposed schemas.
3. Push this version to your GitHub repository with `render.yaml` in the root. Keep your .env out of Git. In [Render](https://dashboard.render.com/), select **New → Blueprint**, connect the repository and choose the branch containing this version. The preview should show **one Free web service**, with no paid disk or Render database. Check that both provider dashboards show the free plan.
4. Enter the settings below when Render asks. Replace HOST with the actual Session pooler hostname. Enter values without quotes.

| Render setting | What to enter |
|---|---|
| SPRING_DATASOURCE_URL | jdbc:postgresql://HOST:5432/postgres?sslmode=require&currentSchema=faculty_registry |
| DB_USER | Full Session pooler username from Supabase Connect |
| DB_PASSWORD | Database password you chose when creating the Supabase project |
| SUPABASE_URL | Supabase project URL, typically https://PROJECT_REF.supabase.co |
| SUPABASE_SERVICE_ROLE_KEY | Legacy service_role JWT from step 1 |
| GOOGLE_CLIENT_ID | Google web client ID from your working local setup |
| GOOGLE_CLIENT_SECRET | Corresponding Google web client secret |
| ADMIN_EMAIL | Verified email you use for Admin login |

5. Deploy, wait for Render to say **Live**, then copy the actual HTTPS service URL. In Google Auth Platform → Clients → your existing web client, add that URL followed by `/login/oauth2/code/google` under **Authorized redirect URIs**. Keep the localhost entry. Your existing Google test-user list still applies.
6. Open the live site, register a sample faculty member and save the employee ID. In Supabase Table Editor select schema **faculty_registry** and open **employees**. Check the new row. In Storage open **faculty-photos** and match its filename. Restart or redeploy the Render service, sign back in as Admin, and open `https://YOUR-RENDER-HOST/api/faculty/ID/photo` for the same ID. A successful image lookup verifies both the row and the photo survived.
7. For backups, export the faculty_registry schema and data with pg_dump (use the Session pooler connection and the database password). Separately download the bucket's photos to a private folder on your Arch laptop. Save a fresh pair after important demo registrations. Database dumps do not contain Storage object contents.

Free services have quotas. Render sleeps after 15 minutes without inbound traffic and the first visit can take time. Supabase Free projects can pause after one week of inactivity. Check the dashboards before your viva and keep independent backups. [Render free limits](https://render.com/docs/free) · [Supabase pricing and quotas](https://supabase.com/pricing). The new hosted database starts with the seed courses. Laptop registrations stay in your Docker volumes unless you migrate them.
