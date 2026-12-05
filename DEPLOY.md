# Deploying VoltDrive to an Oracle Cloud VM

What runs on the server, all in Docker:

```
Internet ──443──▶ Caddy ── /api/* ──▶ Spring Boot (app:8080) ──▶ Postgres + pgvector
                    └──── everything else ──▶ React build (/opt/voltdrive/site)
```

- **Caddy** gets the HTTPS certificate, serves the React app and forwards `/api/*` to Spring Boot.
  Frontend and API share one domain, so the refresh cookie works and no CORS setup is needed.
- **Postgres and Spring Boot have no public ports.** Only 80 and 443 are open.

Files used (all in this repo):

| File | What it is |
| ---- | ---------- |
| `docker-compose.prod.yml` | The three services |
| `Dockerfile` | Builds the backend inside Docker (no Java or Maven needed on the server) |
| `deploy/Caddyfile` | HTTPS, static frontend, `/api` proxy |
| `deploy/server-env.example` | Template for the server's `.env` |
| `deploy/backup-db.sh` | Daily database backup |
| `voltdrive-ev-parts/.env.production` | Frontend build settings (`VITE_MOCKED_FEATURES=none`) |

Paths on the server: the backend repo in `/opt/voltdrive/app`, the frontend build in `/opt/voltdrive/site`,
backups in `/opt/voltdrive/backups`.

Placeholders below: `<SERVER_IP>` is the VM's reserved public IP, `<DOMAIN>` your site address.

---

## Before you start (in the Oracle console)

- [ ] The VM is **Running** and you can log in: `ssh -i ~/.ssh/oci_voltdrive ubuntu@<SERVER_IP>`
- [ ] The public IP is **reserved** (instance → Attached VNICs → VNIC → IPv4 Addresses → Edit → "No public IP",
      save, then Edit → "Reserved public IP" → create `voltdrive-ip`). Use the reserved IP from now on.
- [ ] The subnet's **security list** allows ingress TCP 80 and 443 from `0.0.0.0/0` (and 22 for SSH).

---

## 1. Prepare the server

Log in, then:

```bash
# Oracle's Ubuntu images block ports with iptables, even when the security list allows them.
sudo iptables -I INPUT 6 -m state --state NEW -p tcp --dport 80 -j ACCEPT
sudo iptables -I INPUT 6 -m state --state NEW -p tcp --dport 443 -j ACCEPT
sudo iptables -I INPUT 6 -m state --state NEW -p udp --dport 443 -j ACCEPT
sudo netfilter-persistent save

# Updates, automatic security updates, protection against SSH password guessing.
sudo apt update && sudo apt -y upgrade
sudo apt -y install unattended-upgrades fail2ban git

# Docker
curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker ubuntu
sudo timedatectl set-timezone Asia/Kolkata

# Folders
sudo mkdir -p /opt/voltdrive/site /opt/voltdrive/backups
sudo chown -R ubuntu:ubuntu /opt/voltdrive

exit
```

Log in again (so the `docker` group applies) and check:

```bash
docker run --rm hello-world        # prints "Hello from Docker!"
```

If `sudo apt -y upgrade` mentions a new kernel, reboot once: `sudo reboot`, wait a minute, log in again.

## 2. Domain

The site needs a hostname for HTTPS. Pick one:

- **Your own domain (recommended):** at your DNS provider, add an **A record**, for example `shop` →
  `<SERVER_IP>`. With Cloudflare, set it to "DNS only" (grey cloud). Then `<DOMAIN>` is `shop.yourdomain.com`.
- **No domain yet:** use the free wildcard DNS service sslip.io. Write the IP with dashes, for example
  `140-238-1-2.sslip.io` for `140.238.1.2`. It already points at your server, and Caddy can get a real
  certificate for it. Switch to your own domain later by changing `DOMAIN` and restarting Caddy.

Check from your Mac (it should print the IP):

```bash
dig +short <DOMAIN>
```

## 3. Get the backend code onto the server

The server deploys whatever is pushed to GitHub, so first commit and push the branch you want to deploy
(including these deployment files) from your Mac.

**If the repository is public:**

```bash
git clone --branch <BRANCH> https://github.com/<github-user>/ecom.git /opt/voltdrive/app
```

**If it's private**, give the server a read-only deploy key:

```bash
ssh-keygen -t ed25519 -f ~/.ssh/github_deploy -N "" -C voltdrive-server
cat ~/.ssh/github_deploy.pub
```

On GitHub: repository → **Settings → Deploy keys → Add deploy key** → paste the line, leave
"Allow write access" **off** → Add. Then:

```bash
cat >> ~/.ssh/config <<'EOF'
Host github.com
  IdentityFile ~/.ssh/github_deploy
  IdentitiesOnly yes
EOF
git clone --branch <BRANCH> git@github.com:<github-user>/ecom.git /opt/voltdrive/app
```

## 4. Server settings (the `.env` file)

```bash
cd /opt/voltdrive/app
cp deploy/server-env.example .env
chmod 600 .env

# Generate the secrets, then paste them into the file:
openssl rand -hex 24        # for DB_PASSWORD
openssl rand -base64 32     # for JWT_SECRET

nano .env                   # fill in every <...>; save with Ctrl+O, Enter, Ctrl+X
```

Decide these before the first start:

| Setting | Recommendation |
| ------- | -------------- |
| `PAYMENT_SIMULATOR_ENABLED` | `true` lets customers mark their own orders as paid. Fine for a demo; don't take real orders with it |
| `SEED_DEMO_DATA` | `true` loads the 25 sample products. Use `false` if you'll add real products yourself |
| `SWAGGER_ENABLED` | `false` in production (the API docs aren't proxied by Caddy anyway) |
| `ADMIN_EMAIL` / `ADMIN_PASSWORD` | Creates the first admin on first start; you can delete them from the file afterwards |

`.env` is git-ignored, so `git pull` never touches it. Keep a copy of it somewhere safe, such as a password manager.

## 5. Build and upload the frontend (on your Mac)

```bash
cd ~/Desktop/Projects/Spring/ecom/voltdrive-ev-parts
npm ci
npm run build
rsync -avz --delete -e "ssh -i ~/.ssh/oci_voltdrive" dist/ ubuntu@<SERVER_IP>:/opt/voltdrive/site/
```

`.env.production` makes this build call the real API at `/api` (`VITE_MOCKED_FEATURES=none`).

## 6. Start everything (on the server)

```bash
cd /opt/voltdrive/app
docker compose -f docker-compose.prod.yml up -d --build
```

The first build downloads Maven dependencies and takes a few minutes. Then watch the logs:

```bash
docker compose -f docker-compose.prod.yml logs -f app      # wait for "Started EcomApplication"; Ctrl+C to leave
docker compose -f docker-compose.prod.yml logs caddy       # look for "certificate obtained successfully"
```

Shortcut for the rest of this guide (add it to `~/.bashrc` to keep it):

```bash
alias dc='docker compose -f /opt/voltdrive/app/docker-compose.prod.yml'
```

## 7. Check it works

- [ ] `https://<DOMAIN>` opens the storefront with a padlock in the address bar.
- [ ] `curl -s https://<DOMAIN>/api/products | head -c 300` returns JSON.
- [ ] `dc ps` shows `postgres` (healthy), `app` and `caddy` running.
- [ ] Sign in as the admin from `.env`, then **reload the page**: you stay signed in (the refresh cookie works).
- [ ] Place an order, pay with the simulator, and see it under Admin → Orders.
- [ ] The chat answers.
- [ ] From your Mac, the database is **not** reachable: `nc -zv -w 3 <SERVER_IP> 5432` should fail.

Then remove `ADMIN_PASSWORD` from `.env` if you like, and run `dc up -d` to apply it.

## 8. Updating

**Backend:**

```bash
cd /opt/voltdrive/app
./deploy/backup-db.sh                 # backup first: tables change automatically on start
git pull
dc up -d --build
dc logs -f app
```

**Frontend:** repeat step 5 on your Mac. No restart needed.

**After changing `.env`:** `dc up -d` (Compose recreates the containers whose settings changed).

## 9. Backups

### Daily local backup

```bash
/opt/voltdrive/app/deploy/backup-db.sh     # test it once
ls -lh /opt/voltdrive/backups
crontab -e                                  # choose nano, then add this line:
```

```
30 2 * * * /opt/voltdrive/app/deploy/backup-db.sh >> /opt/voltdrive/backups/backup.log 2>&1
```

That runs every night at 02:30 and keeps 14 days of dumps.

### Off-server copy to Object Storage (recommended)

Local dumps disappear with the VM, so also copy them to the `voltdrive-backups` bucket. The VM signs in as
itself (an "instance principal"), so no keys are stored on it.

1. **Console:** Identity & Security → Domains → Default domain → **Dynamic groups** → Create:
   - Name `voltdrive-vms`, rule: `ALL {instance.compartment.id = '<voltdrive compartment OCID>'}`
     (copy the OCID from Identity & Security → Compartments → voltdrive).
2. **Console:** Identity & Security → **Policies** → compartment `voltdrive` → Create policy:
   ```
   Allow dynamic-group voltdrive-vms to manage objects in compartment voltdrive where target.bucket.name = 'voltdrive-backups'
   ```
3. **Server:** install the OCI CLI and test:
   ```bash
   bash -c "$(curl -fsSL https://raw.githubusercontent.com/oracle/oci-cli/master/scripts/install/install.sh)" -- --accept-all-defaults
   exec bash -l
   oci os ns get --auth instance_principal     # prints your namespace; policies can take a few minutes
   ```
4. Run `crontab -e` and make it look like this (the PATH line lets cron find `oci`; `BACKUP_BUCKET` turns on the upload):
   ```
   PATH=/home/ubuntu/bin:/usr/local/bin:/usr/bin:/bin
   BACKUP_BUCKET=voltdrive-backups
   30 2 * * * /opt/voltdrive/app/deploy/backup-db.sh >> /opt/voltdrive/backups/backup.log 2>&1
   ```
5. In the bucket, add a lifecycle rule to delete objects older than 14 days (stays within the free 20 GB).

### Restoring a backup

Into an **empty** database, i.e. on a new server. (On an existing server, `dc down -v` empties it, and **deletes all
current data**, so only do that when you mean to.)

```bash
dc up -d postgres
gunzip -c /opt/voltdrive/backups/springdb-YYYYMMDD-HHMMSS.sql.gz | \
  dc exec -T postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB"'
dc up -d
```

Test a restore once, so you know it works before you need it.

## 9a. Product images (Object Storage)

Admins upload product photos from the product form. Spring Boot checks each file (JPEG, PNG or WebP by its bytes,
5 MB max), stores it in the `volt_bucket` bucket as `products/<random-id>.<ext>`, and saves the public URL in the
product. Shoppers' browsers load the images straight from Object Storage.

```
Admin form ──POST /api/admin/products/images──▶ Spring Boot ──PutObject (instance principal)──▶ volt_bucket
     ◀────────────── { "url": "https://objectstorage.<region>.oraclecloud.com/n/<ns>/b/volt_bucket/o/products/…" }
```

1. **Console:** Object Storage → Buckets → `volt_bucket` → **Edit Visibility → Public**, and leave
   "Allow users to list objects" **unticked**. (Never make `voltdrive-backups` public.)
2. **Console:** Identity & Security → Policies → the policy from section 9 → **Edit Policy Statements** → add:
   ```
   Allow dynamic-group voltdrive-vms to manage objects in compartment voltdrive where target.bucket.name = 'volt_bucket'
   ```
   If you skipped the backup setup, create the `voltdrive-vms` dynamic group first (section 9, step 1).
   If the bucket is in another compartment, use that compartment's name.
3. **Server:** in `.env`, set `IMAGES_BUCKET=volt_bucket`, then `dc up -d --build`.
4. **Check:** upload an image in Admin → Products → Edit; it should preview, and opening the image URL in a
   private window should show it. `dc logs app | grep -i "image uploads"` prints the bucket URL in use.

| Problem | Check |
| ------- | ----- |
| 503 "Image uploads aren't set up on this server" | `IMAGES_BUCKET` is empty in `.env` |
| 503 "Image uploads are unavailable right now" | `dc logs app`: usually the policy is missing (404/`NotAuthorizedOrNotFound`) or still propagating (wait a few minutes) |
| Upload works but the image doesn't load | The bucket isn't Public |

Locally (on your Mac) the VM's identity isn't available: either leave `IMAGES_BUCKET` empty (uploads off; paste URLs)
or set `OCI_AUTH=config-file` with an API key in `~/.oci/config` (`oci setup config`).

## 10. Useful commands

```bash
dc ps                              # status
dc logs -f app                     # backend logs (also: caddy, postgres)
dc restart app                     # restart one service
dc down                            # stop everything (data is kept)
dc exec postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB"'   # SQL shell
docker system df                   # disk used by Docker
docker image prune -f              # remove old images after updates
df -h /                            # free disk space
```

## 11. Troubleshooting

| Problem | Check |
| ------- | ----- |
| Browser can't connect at all | Security list has 80/443; you ran the `iptables` commands in step 1; `dc ps` shows caddy running |
| Caddy log: certificate errors | `dig +short <DOMAIN>` must print the server IP; port 80 must be reachable (Let's Encrypt checks it); with Cloudflare use "DNS only" |
| Site loads, but API calls fail (502) | `dc logs app`: the app may still be starting, or a setting in `.env` is missing |
| `Could not resolve placeholder 'JWT_SECRET'` | The variable is missing or empty in `.env` |
| Signed out after every reload | Open the site via `https://<DOMAIN>`, not the IP; the cookie needs HTTPS and one domain |
| Storefront shows demo accounts / mock data | The frontend was built without the updated `.env.production`; rebuild and rsync (step 5) |
| 429 Too Many Requests on sign-in | Rate limit (10 attempts per account per 15 min). Wait, or `dc restart app` |
| Disk filling up | `docker image prune -f`; old backups in `/opt/voltdrive/backups` |

## 12. Before the trial credits run out (2 January 2027)

This VM runs on trial credits (`VM.Standard.E5.Flex`). When the trial ends, Oracle stops paid resources and
later deletes them. **Around 28 December 2026**, pick one:

- **Upgrade to Pay As You Go and keep this VM** (it then costs money each month), or
- **Move to a free Ampere A1 VM** (upgrading to Pay As You Go makes A1 capacity much easier to get; A1 stays free):
  1. Create the A1 VM (Ubuntu 24.04 aarch64, same network) and do steps 1, 3 and 4 on it. Copy `.env` from the old server.
  2. On the old server: `./deploy/backup-db.sh`, then copy the newest dump to the new server
     (`scp` via your Mac, or download it from the bucket).
  3. On the new server: restore the dump (section 9), upload the frontend (step 5), then `dc up -d --build`.
     The images are multi-architecture, so the same files work on ARM.
  4. Move the **reserved IP** to the new VM (old VM's VNIC → "No public IP"; new VM's VNIC → "Reserved public IP"
     → `voltdrive-ip`). DNS doesn't need to change.
  5. Check section 7 again, then terminate the old VM.

## 13. Security checklist

- [ ] SSH only with keys (the Oracle image disables passwords); restrict port 22 to your IP in the security list if you can.
- [ ] Each developer has their own SSH key in `~/.ssh/authorized_keys`; remove keys when people leave.
- [ ] `.env` has `chmod 600`, and a copy is kept in a password manager.
- [ ] `SWAGGER_ENABLED=false`; the payment simulator only while it's a demo.
- [ ] Unattended upgrades on (step 1); `dc pull && dc up -d --build` every few weeks for image updates.
- [ ] Backups run, an off-server copy exists, and a restore has been tested.
- [ ] A budget alert is set in Billing (Budgets).
