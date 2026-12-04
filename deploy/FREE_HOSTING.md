# Free hosting with persistent faculty records

Use one Oracle Cloud Always Free Ubuntu VM. Your existing Spring Boot application, PostgreSQL database and photograph directory run there in Docker. Caddy supplies public HTTPS. Choose only resources that fit the Always Free allocation in your home region. Capacity varies. Oracle may reclaim idle VMs. Keep a recent backup on a second machine. Check the [Always Free resource rules](https://docs.oracle.com/en-us/iaas/Content/FreeTier/freetier_topic-Always_Free_Resources.htm).

1. In Oracle Cloud open Compute → Instances → Create instance. Choose Ubuntu 24.04, a public subnet, a public IPv4 address and an Always Free eligible Ampere A1 Flex configuration. For a new account with unused quota, 1 OCPU, 6 GB RAM and the default approximately 50 GB boot disk fit the documented allocation. Check eligibility and the price summary. Save the SSH private key. Allow inbound TCP 80 and 443 for visitors in the subnet security list or network security group and in any active OS firewall. Restrict SSH (22) to your own IP. PostgreSQL stays on Docker's internal network.
2. Pick a free DNS hostname, for example from [Duck DNS](https://www.duckdns.org/), and point it to the VM's public IPv4. Update it if the address changes.
3. On Arch, extract the updated project ZIP. From inside its folder, copy the source to the VM. Replace KEY and IP below. This transfer excludes your laptop secrets, build output and Git history.

       chmod 600 KEY
       ssh -i KEY ubuntu@IP 'mkdir -p ~/faculty-registration'
       tar --exclude=.git --exclude=.env --exclude=node_modules --exclude=target --exclude=dist -czf - . | ssh -i KEY ubuntu@IP 'tar -xzf - -C ~/faculty-registration'
       ssh -i KEY ubuntu@IP

4. On the Ubuntu VM install Docker and Compose. Ubuntu 24.04 supplies both packages. After adding the group, exit SSH and reconnect for the group change to apply.

       sudo apt update
       sudo apt install -y docker.io docker-compose-v2
       sudo systemctl enable --now docker
       sudo usermod -aG docker "$USER"

5. On the VM, enter the project directory and prepare the settings.

       cd ~/faculty-registration
       cp .env.example .env
       chmod 600 .env
       nano .env

   Fill in the Google client ID, secret and Admin email from the working laptop setup. Choose a fresh DB_PASSWORD for this new server. Add SITE_HOST=your-name.duckdns.org on a separate line, using your actual hostname without a scheme or slash. Save with Ctrl+O, Enter, Ctrl+X.
6. Start the public deployment on the VM.

       docker compose -f compose.yaml -f compose.live.yaml up -d --build
       docker compose -f compose.yaml -f compose.live.yaml ps

   Open https://YOUR-HOST/actuator/health and look for UP. If HTTPS fails, check DNS and the inbound firewall rules, then inspect the https service logs. Keep the project folder name constant so Docker uses the same named volumes on future deploys.
7. In Google Auth Platform → Clients, open the existing web client. Add https://YOUR-HOST/login/oauth2/code/google to Authorized redirect URIs and keep the localhost entry. Open the HTTPS homepage, sign in and register a sample faculty member. Save the employee ID. Restart the app with docker compose restart web. Sign back in as Admin and open https://YOUR-HOST/api/faculty/ID/photo using the actual ID. The portrait lookup requires both the PostgreSQL row and its file. The registration form starts blank for each new employee.
8. Back up after every important registration session. On the VM, from the project root run:

       bash deploy/backup.sh

   The script briefly stops registration, dumps PostgreSQL and archives the photos, checks both archives can be read, and restarts the app. On Arch copy the resulting directory from the printed path with scp -i KEY -r ubuntu@IP:/actual/backup/path ./ . Store it privately and separately from GitHub. Save your environment settings securely too. Data after the last backup can be lost if the disk is lost. A restore drill on a fresh VM gives stronger assurance than an archive listing.
9. For recovery, use a new VM and an empty project volume set. Configure .env as above. From the project root, set BACKUP to the absolute path of the uploaded backup directory. Restore before starting the web service. These commands assume the original faculty database/user names.

       docker compose build web
       docker compose up -d --wait db
       docker compose exec -T db pg_restore --exit-on-error --no-owner -U faculty -d faculty < "$BACKUP/faculty.dump"
       docker compose run --rm --no-deps -T --entrypoint tar web -C /var/data/photos -xzf - < "$BACKUP/photos.tar.gz"
       docker compose -f compose.yaml -f compose.live.yaml up -d

   Verify a known employee ID and portrait. For routine redeploys use the up command in step 6. Keep the VM disk and Docker volumes. The command docker compose down -v removes named volumes and erases their data.

The live database starts with the course catalogue. Existing laptop registrations stay on your laptop unless you transfer a database and photo backup. Running these steps on your server is required to obtain a public URL.
