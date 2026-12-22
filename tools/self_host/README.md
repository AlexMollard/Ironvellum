# Run the optional backend on your PC

The Android training log and phone training-file sharing/import run without this stack. Set up Supabase when you want your own accounts, sync, social features or signed-in web viewer.

Use Linux or a Linux home directory inside WSL2. Manual `prepare` needs Python 3.9+, Node 16+, OpenSSL, sh and sed. The one-command `deploy` builds the web dashboard and therefore needs Node.js 22.12+ and npm 10+. Starting the services needs a running local Docker Engine with the Compose plugin and enough space for the database and container images. The initial source and image downloads need internet access. Keep the installation in a private directory on a persistent local disk. The scripts use the local Docker Unix socket, including a rootless socket selected with `DOCKER_HOST=unix:///...`. The upstream stack uses fixed container names, so use a Docker engine without another Supabase stack occupying those names. See the [upstream installation and hardware guide](https://supabase.com/docs/guides/self-hosting/docker).

## One-command public deployment

Use Linux or WSL2 on the machine that will host Ironvellum. Run the command there, not from a development checkout that is not meant to host the services. Choose a public DNS hostname and point it at that machine with ports 80 and 443 reachable before deployment; the command never changes DNS itself.

From the checkout, choose a new private directory under your home folder and deploy:

```sh
stack="$HOME/ironvellum-supabase"
python3 tools/self_host/stack.py deploy "$stack" --domain training.example.com
```

Replace `training.example.com` with the real public hostname. `deploy` prepares the pinned Supabase revision, generates private credentials, configures Supabase Auth for that HTTPS origin, builds the web dashboard with deployment-time settings, validates Compose, starts the stack, installs the current schema on a fresh database, and prints the public client configuration.

Caddy obtains and renews its public certificate. It serves the web dashboard at the hostname and forwards only the Supabase Auth, REST, Storage, Realtime and Functions API routes to the internal gateway. Supabase Studio, Postgres and the pooler stay private. No service-role or signing key is copied into the web bundle.

The completed private directory contains `client-config.json` with only the public URL and publishable key. Enter those values in **Settings → Advanced → Use my own backend** on the phone, or use the hosted web page at the configured domain.

The generated stack enables email auto-confirmation for the first private setup and disables phone signup. After creating the owner account, set `DISABLE_SIGNUP=true` in `$stack/.env` and restart the stack if the installation should remain single-user. Password recovery requires working SMTP settings; configure those before relying on account recovery. The public origin, key generation and schema are tested automatically, while DNS, certificate issuance, email delivery and phone reachability remain operator checks.

Rerunning the same command is idempotent: it keeps credentials and data and rebuilds the web bundle. A domain change requires `--change-domain` because Auth and existing email links depend on the old origin. An existing database with a schema older than 38 is never migrated or reset implicitly; back it up and apply the documented in-place patch path first.

## Manual preparation and recovery

The lower-level commands remain available when starting, schema installation or troubleshooting must be controlled separately:

```sh
stack="$HOME/ironvellum-supabase"
python3 tools/self_host/stack.py prepare "$stack"
python3 tools/self_host/stack.py check "$stack"
python3 tools/self_host/stack.py start "$stack"
python3 tools/self_host/stack.py status "$stack"
python3 tools/self_host/stack.py schema "$stack"
```

Prepare downloads the required files from the [pinned Supabase revision](https://github.com/supabase/supabase/tree/189adda99d1b56da55fc5a6ee3f849354aaea92a/docker) and verifies each file against [the SHA-256 lock](upstream.lock.json). Both upstream key generators run inside the newly created private directory. Keep its `.env` on the PC. It contains passwords, private signing keys and the service role credential. If preparation fails, inspect the partial directory and choose another new directory for a retry.

Manual preparation does not add the public Caddy deployment. To include the web viewer and HTTPS ingress, run `deploy` for that installation with its domain.

The gateway listens on the PC's loopback port 8000. Database and pooler ports also bind only to loopback. `deploy` adds Caddy on ports 80 and 443 and allows only the public API route allowlist through it. Studio and administrative endpoints remain private.

A first start records success after Compose reports the services ready. If startup fails or is interrupted, inspect the service logs and preserve partial database and storage files. The helper refuses first-start retries against populated data. For recovery, back up that installation and follow the existing-project upgrade path below. An interrupted start can leave a `.starting` file. Keep it with the recovery evidence. For a clean installation, prepare a new empty directory and resolve any existing container-name conflicts first.

Run `schema` once, after a manual services start and before creating an account. It checks the new installation, then checks for existing application objects, accounts, buckets and stored objects inside the transaction that applies Ironvellum's baseline. A refusal leaves the existing database intact. For existing installations, back up and use the [schema upgrade path](../../supabase/SELF_HOSTING.md#upgrading-an-existing-project). The automatic `deploy` command performs this sequence only when the database has no installed schema beacon.

## Stop, restart and back up

```sh
python3 tools/self_host/stack.py stop "$stack"
python3 tools/self_host/stack.py start "$stack"
python3 tools/self_host/stack.py status "$stack"
```

These commands preserve the installed containers, Caddy certificates and volumes. Keep the installation directory, its private configuration, the database bind mount, stored files and the database configuration volume. For a backup, use an encrypted destination with room for a full copy. With the stack running, create a logical cluster dump as an extra recovery option. The following commands expect a new backup directory and access to the same local Docker engine.

```sh
umask 077
backup="$HOME/ironvellum-backup-$(date +%Y%m%d-%H%M%S)"
mkdir -m 700 "$backup" || exit 1
project=$(cat "$stack/.ironvellum-stack")
db=$(docker compose -p "$project" --env-file "$stack/.env" -f "$stack/docker-compose.yml" ps -q db)
test -n "$db" || exit 1
docker exec "$db" pg_dumpall -U supabase_admin > "$backup/cluster.sql" || exit 1
python3 tools/self_host/stack.py stop "$stack" || exit 1
db_image=$(docker inspect --format '{{.Image}}' "$db")
docker run --rm --network none --read-only --volumes-from "$db:ro" --entrypoint tar "$db_image" \
  -C /etc/postgresql-custom -cf - . > "$backup/db-config.tar" || exit 1
tar -C "$stack" -cpf "$backup/stack.tar" . || exit 1
python3 tools/self_host/stack.py start "$stack"
```

Use an OS backup account able to read Docker-owned database files and preserve permissions. If a copy fails, retain the stopped stack, correct access or disk space, and retry the backup. Protect the dump and archives like credentials. Test recovery into an isolated engine using the same image versions, restore the directory and database configuration volume with their permissions, then verify a disposable sign-in and workout. An existing backup already carries its schema.

The generated Compose configuration, keys and SQL guard are tested independently. A public deployment additionally requires working DNS, phone-trusted TLS and, when enabled, email delivery. The [hosted production MCP](../../server/production_mcp/README.md) remains a separate optional service.
