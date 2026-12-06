"""Prepare an optional private Supabase stack on a Linux/WSL2 PC with Docker Compose."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import secrets
import shutil
import subprocess
from urllib.request import urlopen

HERE = Path(__file__).resolve().parent
REPO = HERE.parents[1]
LOCK = json.loads((HERE / "upstream.lock.json").read_text())
MARKER = ".ironvellum-stack"
BASE = "docker-compose.yml"
OVERLAY = "docker-compose.ironvellum.yml"
CADDYFILE = "Caddyfile"
DOMAIN_MARKER = ".ironvellum-domain"
EXPECTED_SCHEMA_VERSION = 38



def new_directory(path):
    path = path.expanduser().resolve()
    if path == REPO or REPO in path.parents or any((p / ".git").exists() for p in (path, *path.parents)):
        raise ValueError("Choose a new private directory outside a checkout")
    path.mkdir(mode=0o700, parents=False, exist_ok=False)
    if os.name == "posix":
        info = path.stat()
        if info.st_uid != os.geteuid() or info.st_mode & 0o077:
            raise ValueError("Use a filesystem that enforces private directory permissions")
    return path


def write_verified(target, data, expected):
    if hashlib.sha256(data).hexdigest() != expected:
        raise ValueError("Upstream checksum mismatch: " + target.name)
    target.parent.mkdir(mode=0o700, parents=True, exist_ok=True)
    with target.open("xb") as output:
        output.write(data)


def configure_mount_access(work):
    # Docker projects each bind individually below the private install root.
    # The pinned Postgres entrypoint switches user before opening the init SQL.
    volumes = work / "volumes"
    inputs = [*volumes.glob("db/*.sql"), *volumes.glob("api/envoy/*"), volumes / "pooler/pooler.exs"]
    for file in inputs:
        file.chmod(0o644)
    functions = volumes / "functions"
    functions.chmod(0o755)
    for path in functions.rglob("*"):
        path.chmod(0o755 if path.is_dir() else 0o644)
    # The storage writer runs as container root; imgproxy reads via UID 999.
    (volumes / "storage").chmod(0o755)
    (volumes / "snippets").chmod(0o700)  # Studio writes as container root.

def compose_command(work, project, include_overlay=True):
    socket = os.environ.get("DOCKER_HOST", "unix:///var/run/docker.sock")
    if not socket.startswith("unix:///"):
        raise ValueError("A local Docker Unix socket is required")
    command = ["docker", "--host", socket, "compose", "--project-directory", str(work), "-p", project,
               "--env-file", str(work / ".env"), "-f", str(work / BASE)]
    if include_overlay and (work / OVERLAY).exists():
        command.extend(["-f", str(work / OVERLAY)])
    return command


def public_domain(raw):
    domain = raw.strip().lower()
    if domain.endswith("."):
        domain = domain[:-1]
    if len(domain) > 253 or not re.fullmatch(r"(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z]{2,63}", domain):
        raise ValueError("Use a public DNS hostname without a scheme, port or path")
    return domain


def update_env_values(work, updates):
    path = work / ".env"
    lines = path.read_text().splitlines()
    seen = set()
    output = []
    for line in lines:
        if line and not line.lstrip().startswith("#") and "=" in line:
            key = line.split("=", 1)[0]
            if key in updates:
                line = key + "=" + updates[key]
                seen.add(key)
        output.append(line)
    missing = set(updates) - seen
    if missing == {"IRONVELLUM_DOMAIN"}:
        output.extend(["# Ironvellum public hostname", "IRONVELLUM_DOMAIN=" + updates["IRONVELLUM_DOMAIN"]])
        missing.clear()
    if missing:
        raise ValueError("Missing upstream environment keys: " + ", ".join(sorted(missing)))
    path.write_text("\n".join(output) + "\n")
    path.chmod(0o600)



def env_value(work, key):
    prefix = key + "="
    for line in (work / ".env").read_text().splitlines():
        if line.startswith(prefix):
            value = line[len(prefix):].strip()
            if len(value) >= 2 and value[0] == value[-1] and value[0] in "\"'":
                return value[1:-1]
            return value
    raise ValueError("Missing environment key " + key)


def configure_public_install(work, raw_domain, change_domain=False, new_install=False):
    domain = public_domain(raw_domain)
    origin = "https://" + domain
    domain_path = work / DOMAIN_MARKER
    previous = domain_path.read_text().strip() if domain_path.exists() else None
    current_url = env_value(work, "SUPABASE_PUBLIC_URL")
    if previous is None:
        match = re.fullmatch(r"https://([^/]+)/?", current_url)
        if match:
            previous = public_domain(match.group(1))
        elif current_url.startswith("https://") and current_url.rstrip("/") != origin and not change_domain:
            raise ValueError("This installation uses a different public URL; rerun with --change-domain")
    if previous is not None and previous != domain and not change_domain:
        raise ValueError("This installation uses a different domain; rerun with --change-domain")
    redirects = [value.strip() for value in env_value(work, "ADDITIONAL_REDIRECT_URLS").split(",") if value.strip()]
    if previous:
        previous_origin = "https://" + previous
        redirects = [origin if value == previous_origin else value for value in redirects]
    if origin not in redirects:
        redirects.append(origin)
    updates = {
        "IRONVELLUM_DOMAIN": domain,
        "SUPABASE_PUBLIC_URL": origin,
        "API_EXTERNAL_URL": origin + "/auth/v1",
        "SITE_URL": origin,
        "ADDITIONAL_REDIRECT_URLS": ",".join(redirects),
    }
    if new_install:
        updates.update({
            "ENABLE_EMAIL_AUTOCONFIRM": "true",
            "ENABLE_PHONE_SIGNUP": "false",
            "ENABLE_PHONE_AUTOCONFIRM": "false",
        })
    update_env_values(work, updates)
    shutil.copyfile(HERE / OVERLAY, work / OVERLAY)
    shutil.copyfile(HERE / CADDYFILE, work / CADDYFILE)
    domain_path.write_text(domain + "\n")
    return domain


def build_web_install(work):
    web = REPO / "web"
    subprocess.run(["npm", "ci"], cwd=web, check=True)
    env = dict(os.environ, VITE_SUPABASE_URL="", VITE_SUPABASE_KEY="", VITE_GOOGLE_SIGNIN="false",
               IRONVELLUM_SELF_HOST_BUILD="true")
    subprocess.run(["npm", "run", "build"], cwd=web, env=env, check=True)
    target = work / "web-dist"
    target.mkdir(exist_ok=True)
    # Keep old hashed assets for open pages and preserve the bind mount's inode.
    shutil.copytree(web / "dist", target, dirs_exist_ok=True)

    config = {"url": env_value(work, "SUPABASE_PUBLIC_URL"), "key": env_value(work, "SUPABASE_PUBLISHABLE_KEY")}
    runtime = target / "runtime-config.js"
    pending = target / "runtime-config.js.pending"
    pending.write_text("globalThis.IRONVELLUM_CONFIG=" + json.dumps(config, separators=(",", ":")) + ";\n")
    pending.replace(runtime)
    return config


def require_deploy_tooling():
    if os.name != "posix":
        raise ValueError("Deploy requires Linux or a Linux home directory inside WSL2")
    if not shutil.which("npm"):
        raise ValueError("Deploy requires npm 10+ and Node.js 22.12+")
    version = subprocess.check_output(["node", "-p", "process.versions.node"], text=True).strip().split(".")
    if tuple(int(part) for part in version[:2]) < (22, 12):
        raise ValueError("Deploy requires Node.js 22.12+ to build the web dashboard")


def compose_environment(work, project, include_overlay=True):
    env = {key: os.environ[key] for key in ("PATH", "HOME", "XDG_RUNTIME_DIR", "DOCKER_CONFIG") if key in os.environ}
    return compose_command(work, project, include_overlay), env


def reload_caddy(work, project):
    cmd, env = compose_environment(work, project)
    subprocess.run([*cmd, "exec", "-T", "caddy", "caddy", "reload", "--config", "/etc/caddy/Caddyfile"],
                   cwd=work, env=env, check=True)


def schema_version(work, project):
    cmd, env = compose_environment(work, project)
    probe = subprocess.run([*cmd, "exec", "-T", "db", "psql", "-X", "-U", "supabase_admin", "-d", "postgres",
                            "-Atc", "select to_regprocedure('public.schema_version()') is not null;"], cwd=work, env=env,
                           capture_output=True, text=True, check=True)
    if probe.stdout.strip() != "t":
        return None
    result = subprocess.run([*cmd, "exec", "-T", "db", "psql", "-X", "-U", "supabase_admin", "-d", "postgres",
                             "-Atc", "select public.schema_version();"], cwd=work, env=env,
                            capture_output=True, text=True, check=True)
    return int(result.stdout.strip())


def write_client_config(work, config):
    target = work / "client-config.json"
    target.write_text(json.dumps(config, indent=2) + "\n")
    target.chmod(0o600)

def prepare(path):
    if os.name != "posix":
        raise ValueError("Use Linux or a Linux home directory inside WSL2")
    if not all(shutil.which(tool) for tool in ("sh", "node", "openssl", "sed")):
        raise ValueError("Prepare requires sh, Node.js 16+, openssl and sed")
    if int(subprocess.check_output(["node", "-p", "process.versions.node.split('.')[0]"])) < 16:
        raise ValueError("Prepare requires Node.js 16+")
    os.umask(0o077)
    work = new_directory(path)
    for name, digest in LOCK["sha256"].items():
        url = f"https://raw.githubusercontent.com/supabase/supabase/{LOCK['revision']}/docker/{name}"
        with urlopen(url, timeout=30) as reply:
            write_verified(work / name, reply.read(2_000_001), digest)
    configure_mount_access(work)
    # Keep upstream's internal ports and service addresses. Only publish host ports on loopback.
    compose = (work / BASE).read_text()
    for port in ("${API_GW_HTTP_PORT:-${KONG_HTTP_PORT:-8000}}:8000/tcp",
                 "${POSTGRES_PORT}:5432", "${POOLER_PROXY_PORT_TRANSACTION}:6543"):
        entry = "      - " + port
        if compose.count(entry) != 1:
            raise ValueError("Review host ports for the pinned Compose revision")
        compose = compose.replace(entry, '      - "127.0.0.1:' + port + '"')
    (work / BASE).write_text(compose)
    env = (work / ".env.example").read_text()
    env = env.replace("POOLER_TENANT_ID=your-tenant-id", "POOLER_TENANT_ID=" + secrets.token_hex(12))
    env = env.replace("OPENAI_API_KEY=sk-proj-xxxxxxxx", "OPENAI_API_KEY=")
    env += "\n# Ironvellum public hostname\nIRONVELLUM_DOMAIN=\n"
    (work / ".env").write_text(env)
    # Both verified upstream key generators print secrets. Keep their streams private.
    for script in ("generate-keys.sh", "add-new-auth-keys.sh"):
        subprocess.run(["sh", "utils/" + script, "--update-env"], cwd=work, stdin=subprocess.DEVNULL,
                       stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, check=True)
    # The upstream script can return success with a warning after a failed Compose edit.
    active = (work / BASE).read_text()
    for key in ("GOTRUE_JWT_KEYS", "API_JWT_JWKS", "JWT_JWKS", "SUPABASE_JWKS"):
        if not re.search(r"^      " + key + ":", active, re.MULTILINE):
            raise ValueError("Incomplete asymmetric key configuration")
    for suffix in (".old", ".bak"):
        (work / (".env" + suffix)).unlink(missing_ok=True)
    project = "iv-" + secrets.token_hex(8)
    (work / MARKER).write_text(project)
    print(f"Prepared {work}. Review its private .env before starting.")


def fresh_schema_sql():
    baseline = (REPO / "supabase/migrations/0001_baseline.sql").read_text(encoding="utf-8")
    # The baseline's final migrated section has its own BEGIN and ends in COMMIT.
    # Enclose its earlier statements and the freshness check in that same transaction.
    if baseline.count("\nbegin;\n") != 1 or not baseline.rstrip().endswith("\ncommit;"):
        raise ValueError("Review baseline transaction boundaries before applying")
    return (HERE / "fresh.sql").read_text() + "\n" + baseline.replace("\nbegin;\n", "\n")


def operate(work, project, action):
    # Constrain Compose to a local Unix socket and this project's explicitly named files.
    cmd, env = compose_environment(work, project)
    fresh = work / ".fresh-start"
    confirmed = "healthy " + project
    recorded = None
    if action in ("start", "schema"):
        try:
            recorded = fresh.read_text()
        except FileNotFoundError:
            pass
    if recorded is not None and recorded != confirmed:
        raise ValueError("Unconfirmed start record. Inspect the installation and follow the recovery guide.")
    if action == "start" and recorded is None:
        # Exclusive creation also fences concurrent first starts. A hard interruption
        # leaves an unconfirmed file and requires inspection before retrying.
        starting = work / ".starting"
        with starting.open("x") as pending:
            pending.write(confirmed)
        try:
            data = work / "volumes/db/data"
            storage = work / "volumes/storage"
            if (data.exists() and any(data.iterdir())) or any(p.name != ".gitkeep" for p in storage.iterdir()):
                raise ValueError("Existing database or storage files found. Follow the backup and upgrade guide.")
            subprocess.run([*cmd, "up", "-d", "--wait"], cwd=work, env=env, check=True)
            starting.replace(fresh)
        except BaseException:
            starting.unlink(missing_ok=True)
            raise
        return
    if action == "schema":
        if recorded is None:
            raise ValueError("Schema setup requires a fresh stack started by this helper")
        subprocess.run([*cmd, "exec", "-T", "db", "psql", "-X", "-U", "supabase_admin", "-d", "postgres",
                        "-v", "ON_ERROR_STOP=1"], cwd=work, env=env, input=fresh_schema_sql().encode(), check=True)
    else:
        args = {"start": ["up", "-d", "--wait"], "stop": ["stop"], "status": ["ps"],
                "check": ["config", "--quiet"]}[action]
        subprocess.run([*cmd, *args], cwd=work, env=env, check=True)


def deploy(path, domain, change_domain=False):
    domain = public_domain(domain)
    require_deploy_tooling()
    work = path.expanduser().resolve()
    new_install = not work.exists()
    if new_install:
        prepare(work)

    project_path = work / MARKER
    if not project_path.exists():
        raise ValueError("Existing directory is not an Ironvellum self-host installation")
    project = project_path.read_text().strip()
    if not re.fullmatch(r"iv-[0-9a-f]{16}", project):
        raise ValueError("Unrecognized stack directory")
    if (work / ".fresh-start").exists():
        cmd, env = compose_environment(work, project, include_overlay=False)
        subprocess.run([*cmd, "up", "-d", "--wait", "db"], cwd=work, env=env, check=True)
        installed = schema_version(work, project)
        if installed is not None and installed != EXPECTED_SCHEMA_VERSION:
            raise ValueError(
                f"Database schema is {installed}; this checkout expects {EXPECTED_SCHEMA_VERSION}. "
                "Back up and apply the documented in-place patches before deploying."
            )
    configure_public_install(work, domain, change_domain, new_install)
    config = build_web_install(work)
    operate(work, project, "check")
    operate(work, project, "start")
    reload_caddy(work, project)
    installed = schema_version(work, project)
    if installed is None:
        operate(work, project, "schema")
        installed = schema_version(work, project)
    if installed != EXPECTED_SCHEMA_VERSION:
        raise ValueError(
            f"Database schema is {installed}; this checkout expects {EXPECTED_SCHEMA_VERSION}. "
            "Back up and apply the documented in-place patches before deploying."
        )
    write_client_config(work, config)
    print("Deployed " + config["url"])
    print("Public Android/web configuration: " + str(work / "client-config.json"))
    print("After DNS reaches this host, verify https://" + public_domain(domain) + " and create the first account.")



def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("action", choices=("prepare", "deploy", "check", "start", "status", "schema", "stop"))
    parser.add_argument("directory", type=Path)
    parser.add_argument("--domain", help="public DNS hostname used by the deployed dashboard and API")
    parser.add_argument("--change-domain", action="store_true", help="approve changing an existing backend origin")
    options = parser.parse_args()
    work = options.directory.expanduser().resolve()
    if options.action == "prepare":
        prepare(work)
        return
    if options.action == "deploy":
        if not options.domain:
            parser.error("deploy requires --domain")
        deploy(work, options.domain, options.change_domain)
        return
    if options.change_domain:
        parser.error("--change-domain is only valid with deploy")
    project = (work / MARKER).read_text().strip()
    if not re.fullmatch(r"iv-[0-9a-f]{16}", project):
        raise ValueError("Unrecognized stack directory")
    operate(work, project, options.action)


if __name__ == "__main__":
    main()
