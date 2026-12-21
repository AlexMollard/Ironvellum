"""Drive Ironvellum on whatever Android target is available.

The phone is not always plugged in, so this resolves a target in one place:
a running emulator first, then a USB device. Everything else in the repo's
verification loop (install, launch, screenshot, tap by label) goes through here
so no session has to rebuild the adb incantations by hand.

    python tools/device.py up                 # cold boot the emulator if none is running (a phone does not count)
    python tools/device.py install             # build output -> target
    python tools/device.py launch
    python tools/device.py shot today          # .tmp/shots/today.png
    python tools/device.py labels              # visible text, for finding a tap target
    python tools/device.py tap "SKILL TREE"    # tap by visible text
    python tools/device.py tap --desc Codex    # tap by content-desc (nav bar)
    python tools/device.py down                # stop the emulator
    python tools/device.py lock -- <cmd> ...   # run <cmd> holding the shared emulator lock (self-healing)

Screenshots land in .tmp/shots so they stay out of git.
"""

from __future__ import annotations

import argparse
import atexit
import contextlib
import errno
import json
import os
import pathlib
import re
import shutil
import signal
import socket
import subprocess
import sys
import threading
import time
from collections.abc import Callable
from uuid import uuid4

ROOT = pathlib.Path(__file__).resolve().parents[1]


def sdk_path(environment=None, *, repo_root=None, home=None, platform=None):
    """Resolve this computer's SDK without depending on another checkout or drive."""
    env = os.environ if environment is None else environment
    repo = ROOT if repo_root is None else pathlib.Path(repo_root)
    home = pathlib.Path.home() if home is None else pathlib.Path(home)
    platform = sys.platform if platform is None else platform
    configured = env.get("ANDROID_HOME") or env.get("ANDROID_SDK_ROOT")
    if configured:
        return pathlib.Path(configured).expanduser()
    try:
        properties = (repo / "local.properties").read_text(encoding="utf-8-sig")
    except (OSError, UnicodeError):
        properties = ""
    if match := re.search(r"^\s*sdk\.dir\s*[:=]\s*(.+)$", properties, re.MULTILINE):
        configured = pathlib.Path(re.sub(r"\\([\\:= #!])", r"\1", match.group(1).strip())).expanduser()
        return configured if configured.is_absolute() else repo / configured
    adb_name = "adb.exe" if platform == "win32" else "adb"
    found = shutil.which(adb_name, path=env.get("PATH", ""))
    if found:
        platform_tools = pathlib.Path(found).resolve().parent
        if platform_tools.name == "platform-tools":
            return platform_tools.parent
    if platform == "win32":
        return pathlib.Path(env.get("LOCALAPPDATA", home / "AppData/Local")) / "Android/Sdk"
    return home / ("Library/Android/sdk" if platform == "darwin" else "Android/Sdk")


def tool_path(sdk: pathlib.Path, directory: str, name: str) -> pathlib.Path:
    """Find the executable independently of how the SDK directory was selected."""
    if override := os.environ.get(f"IRONVELLUM_{name.upper()}"):
        return pathlib.Path(override).expanduser()
    executable = name + (".exe" if os.name == "nt" else "")
    sdk_tool = sdk / directory / executable
    if sdk_tool.is_file() and os.access(sdk_tool, os.X_OK):
        return sdk_tool
    if found := shutil.which(executable):
        return pathlib.Path(found).absolute()
    return sdk_tool


def choose_avd(available, requested=None):
    """Never guess which disposable emulator to wipe when more than one exists."""
    names = sorted(set(available))
    if requested:
        if requested in names:
            return requested
        sys.exit("Configured AVD is not installed; check IRONVELLUM_AVD and Android's AVD directory settings")
    if len(names) == 1:
        return names[0]
    if not names:
        sys.exit("No AVD is installed; create a disposable test AVD in Android Studio")
    sys.exit("Multiple AVDs are installed; set IRONVELLUM_AVD to your disposable test AVD name")


SDK = sdk_path()
ADB = tool_path(SDK, "platform-tools", "adb")
EMULATOR = tool_path(SDK, "emulator", "emulator")
AVD = os.environ.get("IRONVELLUM_AVD")
PORT = "5554"
# Host GLES exceeded the full-suite watchdog; use the SDK's software GLES path.
GPU = os.environ.get("IRONVELLUM_GPU", "swangle")
APK = ROOT / "app/build/outputs/apk/foss/debug/app-foss-debug.apk"  # :app:assembleFossDebug
PKG = "com.ironvellum.app"
SHOTS = ROOT / ".tmp/shots"


def adb(*args: str, serial: str | None = None, binary: bool = False):
    cmd = [str(ADB)] + (["-s", serial] if serial else []) + list(args)
    out = subprocess.run(cmd, capture_output=True)
    return out.stdout if binary else out.stdout.decode("utf-8", "replace")


def attached() -> list[str]:
    lines = adb("devices").splitlines()[1:]
    return [l.split()[0] for l in lines if l.strip().endswith("device")]


def target() -> str:
    """Emulator wins when both are present: it is the reproducible one."""
    devices = attached()
    if not devices:
        sys.exit("no target attached; run `python tools/device.py up` first")
    return next((d for d in devices if d.startswith("emulator-")), devices[0])


def emulators() -> list[str]:
    """Emulator serials only: a phone on the cable must never count as "an emulator is up"."""
    return [d for d in attached() if d.startswith("emulator-")]


def running_avd(serial: str) -> str | None:
    """Read the AVD name from the emulator console, even when Android is offline."""
    try:
        result = subprocess.run(
            [str(ADB), "-s", serial, "emu", "avd", "name"],
            capture_output=True, text=True, encoding="utf-8", errors="replace",
            timeout=5, check=True,
        )
    except (OSError, subprocess.SubprocessError):
        return None
    lines = [line.strip() for line in result.stdout.splitlines() if line.strip()]
    if len(lines) == 2 and lines[0] and lines[1] == "OK":
        return lines[0]
    return None


def valid_emulator_port(port: str) -> bool:
    """Android emulator console ports are even so ADB reliably detects them."""
    if not re.fullmatch(r"[0-9]{4}", port):
        return False
    number = int(port)
    return 5554 <= number <= 5682 and number % 2 == 0


def shell_ok(serial: str, timeout: float = 10) -> float | None:
    """Seconds one trivial shell round trip took, or None when the shell hangs or package service is gone."""
    started = time.time()
    try:
        out = subprocess.run(
            [str(ADB), "-s", serial, "shell", "getprop sys.boot_completed; pm path android"],
            capture_output=True, text=True, timeout=timeout,
        ).stdout.split()
    except subprocess.TimeoutExpired:
        return None
    if len(out) < 2 or out[0] != "1" or not out[1].startswith("package:"):
        return None
    return time.time() - started


def uptime(serial: str) -> float:
    """Seconds since the emulator booted; infinity when it cannot be read."""
    try:
        return float(adb("shell", "cat", "/proc/uptime", serial=serial).split()[0])
    except (IndexError, ValueError):
        return float("inf")


def tune(serial: str) -> None:
    """Switch the UI animations off: the suite waits on idle, and animations only slow that."""
    for key in ("window_animation_scale", "transition_animation_scale", "animator_duration_scale"):
        adb("shell", "settings", "put", "global", key, "0", serial=serial)
    # A cold boot leaves the screen off and un-awakened, and a touch cannot be injected into that.
    adb("shell", "svc", "power", "stayon", "true", serial=serial)
    adb("shell", "input", "keyevent", "KEYCODE_WAKEUP", serial=serial)
    adb("shell", "wm", "dismiss-keyguard", serial=serial)
    # The test image boots with HWUI drawing off: apps render no frames, so every screenshot and pixel test is black.
    # Apps read it at process start, so it must be set before the app under test launches.
    adb("shell", "setprop", "debug.hwui.drawing_enabled", "1", serial=serial)


def kill(serial: str) -> None:
    """Stop one emulator and wait until its process is gone (a lingering qemu blocks the next boot)."""
    port = serial.split("-", 1)[1]
    adb("emu", "kill", serial=serial)
    time.sleep(2)
    if os.name == "nt":
        subprocess.run(
            ["powershell", "-NoProfile", "-Command",
             "Get-CimInstance Win32_Process -Filter \"Name like 'qemu-system%' or Name='emulator.exe'\""
             f" | Where-Object {{ $_.CommandLine -match '-port {port}( |$)' }}"
             " | ForEach-Object { Stop-Process -Id $_.ProcessId -Force }"],
            capture_output=True, timeout=60,
        )
    time.sleep(2)


def boot(timeout: int = 300, *, port: str = PORT) -> str:
    """Cold boot the emulator: no snapshot is loaded or saved, so every boot starts clean."""
    if not valid_emulator_port(port):
        sys.exit("Use an even Android emulator port between 5554 and 5682")
    serial = f"emulator-{port}"
    env = dict(os.environ)
    try:
        installed = subprocess.run([str(EMULATOR), "-list-avds"], env=env,
                                   capture_output=True, text=True, timeout=15, check=True)
    except (OSError, subprocess.SubprocessError):
        sys.exit("Cannot list Android AVDs; check your SDK and IRONVELLUM_EMULATOR settings")
    avd = choose_avd([name.strip() for name in installed.stdout.splitlines() if name.strip()], AVD)
    # SDK tooling can rewrite the cached AVD defaults; keep the measured gate profile.
    subprocess.Popen(
        [str(EMULATOR), "-avd", avd, "-no-window", "-no-audio", "-no-boot-anim",
         "-gpu", GPU, "-port", port, "-no-snapshot", "-camera-back", "none",
         "-cores", "8", "-memory", "8192"],
        stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, env=env,
        creationflags=(0x00000008 | 0x00000200) if os.name == "nt" else 0,
    )
    deadline = time.time() + timeout
    while time.time() < deadline:
        if serial in emulators() and shell_ok(serial, 5) is not None:
            if running_avd(serial) != avd:
                sys.exit(f"Cannot confirm {serial} is the selected AVD {avd!r}; check the running emulator")
            tune(serial)
            return serial
        time.sleep(2)
    sys.exit("emulator did not finish booting")


def up(timeout: int = 300) -> str:
    """The running emulator, or a freshly booted one. Only emulators count: the phone is never a substitute."""
    running = emulators()
    return running[0] if running else boot(timeout)


def wake(serial: str) -> None:
    adb("shell", "input", "keyevent", "KEYCODE_WAKEUP", serial=serial)
    adb("shell", "input", "swipe", "540", "1900", "540", "700", "250", serial=serial)


def dump(serial: str) -> str:
    adb("shell", "uiautomator", "dump", "/sdcard/ui.xml", serial=serial)
    return adb("shell", "cat", "/sdcard/ui.xml", serial=serial)


def bounds(serial: str, pattern: str) -> tuple[int, int, int, int] | None:
    # [^>]: stay inside one node's attributes. [^/] stopped at the "/" in a resource-id.
    match = re.search(pattern + r'[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', dump(serial))
    return tuple(map(int, match.groups())) if match else None  # type: ignore[return-value]


def loose(needle: str) -> str:
    """Regex for `needle` that treats every apostrophe and quote style as one.

    A typed ' must find a label drawn with a curly apostrophe ("Don’t allow"), and
    the dump may carry either the character or its XML entity.
    """
    # �: the dump arrives through adb's text decode, which can turn a curly mark into U+FFFD.
    apostrophe = "(?:'|‘|’|�|&apos;|&#39;)"
    quote = '(?:\\"|&quot;|“|”)'
    return "".join(
        apostrophe if ch in "'‘’" else quote if ch in '"“”' else re.escape(ch)
        for ch in needle
    )


def tap(serial: str, needle: str, by_desc: bool = False, settle: float = 2.5) -> bool:
    key = "content-desc" if by_desc else "text"
    # Loose match: labels carry padding spaces ("  New Preset") and casing varies.
    box = bounds(serial, rf'{key}="\s*{loose(needle)}[^"]*"')
    if box is None:
        return False
    adb("shell", "input", "tap", str((box[0] + box[2]) // 2), str((box[1] + box[3]) // 2), serial=serial)
    time.sleep(settle)
    return True


def shot(serial: str, name: str) -> pathlib.Path:
    SHOTS.mkdir(parents=True, exist_ok=True)
    path = SHOTS / f"{name}.png"
    path.write_bytes(adb("exec-out", "screencap", "-p", serial=serial, binary=True))
    return path


def crashes(serial: str) -> int:
    return adb("logcat", "-d", "-b", "crash", serial=serial).count("FATAL EXCEPTION")


def apk_age(apk: pathlib.Path, src: pathlib.Path | None = None) -> tuple[float, float | None]:
    """Seconds since the APK was built, and how far it trails the newest source file.

    The second value is None when the APK is at least as new as every file under
    `src`, otherwise the gap in seconds, so a stale build can be called out.
    """
    src = ROOT / "app/src/main" if src is None else src
    built = apk.stat().st_mtime
    newest = max((f.stat().st_mtime for f in src.rglob("*") if f.is_file()), default=0.0)
    return time.time() - built, (newest - built) if newest > built else None


def fmt_age(seconds: float) -> str:
    seconds = int(seconds)
    if seconds < 90:
        return f"{seconds}s"
    if seconds < 5400:
        return f"{seconds // 60}m"
    if seconds < 172800:
        return f"{seconds // 3600}h"
    return f"{seconds // 86400}d"

def main_checkout() -> str:
    """The main checkout, also when run from a worktree: every worktree shares one emulator."""
    here = pathlib.Path(__file__).resolve().parents[1]
    # Resolve from this checkout even when invoked inside another Git command.
    location_keys = {"GIT_DIR", "GIT_WORK_TREE", "GIT_COMMON_DIR"}
    git_env = {key: value for key, value in os.environ.items() if key.upper() not in location_keys}
    try:
        result = subprocess.run(
            ["git", "rev-parse", "--path-format=absolute", "--git-common-dir"],
            cwd=here, env=git_env, capture_output=True, text=True, errors="replace", timeout=3,
        )
        result.check_returncode()
    except (subprocess.SubprocessError, OSError):
        raise OSError("Cannot resolve the main checkout for the shared emulator lock") from None
    common = pathlib.Path(result.stdout.strip())
    if not (
        (here / ".git").exists() and common.is_absolute() and common.name == ".git"
        and (common / "HEAD").is_file() and (common / "objects").is_dir()
    ):
        raise OSError("Cannot verify the main checkout for the shared emulator lock")
    return str(common.resolve().parent)


# The emulator lock is a directory so that a bare `mkdir` (the old shell idiom) still takes it. A holder that
# goes through `emulator_lock` or `device.py lock` also writes OWNER, whose mtime is a heartbeat, so a waiter
# can tell a dead holder from a slow one and take the lock over instead of waiting for a human to clear it.
LOCK = os.path.join(main_checkout(), ".tmp", "emulator.lock")
OWNER = "owner.json"
HEARTBEAT = 30             # seconds between heartbeats from a live holder
HEARTBEAT_STALE = 10 * 60  # a recorded owner that has not beat for this long is dead (or its machine slept)
BARE_STALE = 30 * 60       # a bare mkdir lock has no owner to ask; past this age it is taken over
WAIT_POLL = 15


def pid_alive(pid: int, *, timeout_s: float = 2) -> bool:
    """Return False only when the process is known to be absent."""
    if pid <= 0 or pid > 2**32 - 1 or timeout_s <= 0:
        return True
    if os.name != "nt":
        try:
            os.kill(pid, 0)
        except ProcessLookupError:
            return False
        except (OSError, OverflowError):
            pass
        return True
    try:
        result = subprocess.run(["tasklist", "/FI", f"PID eq {pid}", "/NH", "/FO", "CSV"],
                                capture_output=True, text=True, errors="replace", timeout=timeout_s)
    except (OSError, subprocess.TimeoutExpired):
        return True
    return not (
        result.returncode == 0
        and result.stdout.strip() == "INFO: No tasks are running which match the specified criteria."
    )


def lock_owner(path: str) -> dict | None:
    try:
        with open(os.path.join(path, OWNER), encoding="utf-8") as handle:
            owner = json.load(handle)
            return owner if isinstance(owner, dict) else None
    except (OSError, ValueError):
        return None


def lock_stale(path: str, *, timeout_s: float = 2) -> str | None:
    """Why the lock at `path` has no live holder, or None when it is held (or gone)."""
    now = time.time()
    owner = lock_owner(path)
    try:
        if owner is None:
            age = now - os.stat(path).st_mtime
            return f"no owner recorded and {age / 60:.0f} min old" if age > BARE_STALE else None
        beat = now - os.stat(os.path.join(path, OWNER)).st_mtime
    except OSError:
        return None  # released between the checks
    pid = owner.get("pid")
    if type(pid) is int and owner.get("host") == socket.gethostname() and not pid_alive(pid, timeout_s=timeout_s):
        return f"owner pid {pid} is not running"
    if beat > HEARTBEAT_STALE:
        return f"no heartbeat for {beat / 60:.0f} min"
    return None


@contextlib.contextmanager
def _ownership_transition(deadline: float | None = None):
    """Serialize directory ownership changes. Each entrant opens its own handle.

    The OS drops the lock on close or process exit. Never unlink this file:
    existing handles and new callers must keep coordinating on the same inode.
    """
    with open(LOCK + ".guard", "a+b", buffering=0) as guard:
        guard.seek(0)
        while True:
            try:
                if os.name == "nt":
                    import msvcrt
                    msvcrt.locking(guard.fileno(), msvcrt.LK_NBLCK, 1)
                else:
                    import fcntl
                    fcntl.flock(guard.fileno(), fcntl.LOCK_EX | fcntl.LOCK_NB)
                break
            except OSError as error:
                if error.errno not in (errno.EACCES, errno.EAGAIN, errno.EDEADLK):
                    raise
                pause = 0.05 if deadline is None else min(0.05, deadline - time.monotonic())
                if pause <= 0:
                    raise TimeoutError("Timed out waiting for the shared emulator lock") from None
                time.sleep(pause)
        yield


def lock_take_over(reason: str, *, timeout_s: float = 2, log: Callable[[str], None] = print) -> bool:
    """Clear a previously observed stale lease only if the current owner is still stale."""
    deadline = time.monotonic() + timeout_s
    with _ownership_transition(deadline):
        reason = lock_stale(LOCK, timeout_s=max(0, deadline - time.monotonic()))
        if not reason:
            return False
        shutil.rmtree(LOCK)
    log(f"-- emulator lock was stale ({reason}); taking it over")
    return True


def _write_owner(label: str) -> dict:
    record = {"pid": os.getpid(), "host": socket.gethostname(), "label": label, "started": time.time(),
              "lease": uuid4().hex}
    temporary = os.path.join(LOCK, record["lease"] + ".tmp")
    try:
        with open(temporary, "x", encoding="utf-8") as handle:
            json.dump(record, handle)
        os.replace(temporary, os.path.join(LOCK, OWNER))
    finally:
        pathlib.Path(temporary).unlink(missing_ok=True)
    return record


def lock_acquire(
    label: str, *, timeout_s: float | None = None, log: Callable[[str], None] = print,
) -> dict:
    deadline = None if timeout_s is None else time.monotonic() + timeout_s

    def remaining() -> float:
        return float("inf") if deadline is None else max(0, deadline - time.monotonic())

    os.makedirs(os.path.dirname(LOCK), exist_ok=True)
    waited = False
    while True:
        with _ownership_transition(deadline):
            try:
                os.mkdir(LOCK)
            except FileExistsError:
                budget = remaining()
                if budget <= 0:
                    raise TimeoutError("Timed out waiting for the shared emulator lock")
                reason = lock_stale(LOCK, timeout_s=min(2, budget))
                if remaining() <= 0:
                    continue  # Final nonblocking attempt, without another stale probe.
                if reason:
                    log(f"-- emulator lock was stale ({reason}); taking it over")
                    # Transfer the lease in place. Even a legacy bare mkdir cannot
                    # claim the canonical directory in the middle of a takeover.
                    return _write_owner(label)
                owner = lock_owner(LOCK) or {}
            else:
                try:
                    return _write_owner(label)
                except BaseException:
                    shutil.rmtree(LOCK, ignore_errors=True)
                    raise
        if not waited:
            log(f"-- {LOCK} is held by {owner.get('label', 'another session')}"
                f" (pid {owner.get('pid', '?')}); waiting")
            waited = True
        if (pause := min(WAIT_POLL, remaining())) > 0:
            time.sleep(pause)


def lock_release(record: dict | None = None) -> None:
    """Drop our own lease. A taken-over holder leaves its successor's lease alone."""
    with _ownership_transition():
        owner = lock_owner(LOCK)
        if record is not None:
            ours = owner == record
        else:
            ours = owner and owner.get("pid") == os.getpid() and owner.get("host") == socket.gethostname()
        if ours:
            shutil.rmtree(LOCK, ignore_errors=True)


@contextlib.contextmanager
def emulator_lock(label: str, *, timeout_s: float | None = None, log: Callable[[str], None] = print):
    """Hold the emulator lock that parallel sessions share.

    An install, `pm clear` or uninstall from one session kills another's suite part way through. The lock is
    released however this process ends that Python can see: normal exit, an exception, Ctrl-C, Ctrl-Break and
    SIGTERM (turned into SystemExit so the finally runs). A kill -9 or closed console cannot be caught; those
    leave a lock whose pid is gone or whose heartbeat stopped, and the next waiter takes it over.
    """
    record = lock_acquire(label, timeout_s=timeout_s, log=log)
    done = threading.Event()

    def beat() -> None:
        while not done.wait(HEARTBEAT):
            try:
                with _ownership_transition():
                    if lock_owner(LOCK) == record:
                        os.utime(os.path.join(LOCK, OWNER))
            except OSError:
                pass  # A transient filesystem error can be retried at the next beat.

    def stop(signum, frame) -> None:
        raise SystemExit(128 + signum)

    def release() -> None:
        lock_release(record)

    previous = {}
    if threading.current_thread() is threading.main_thread():
        for name in ("SIGTERM", "SIGBREAK"):
            if hasattr(signal, name):
                previous[getattr(signal, name)] = signal.signal(getattr(signal, name), stop)
    atexit.register(release)
    heartbeat = threading.Thread(target=beat, daemon=True)
    try:
        heartbeat.start()
        yield
    finally:
        done.set()
        if heartbeat.ident is not None:
            heartbeat.join()
        release()
        atexit.unregister(release)
        for signum, handler in previous.items():
            signal.signal(signum, handler)


def locked_env(environ: dict[str, str], emus: list[str]) -> dict[str, str]:
    """The child's environment, pinned to an emulator: a phone on the cable must never run the suite.

    Gradle's connected tasks run on EVERY attached device unless ANDROID_SERIAL names one, and the
    suite clears and uninstalls the app (2026-10-27 it wiped the owner's phone). A serial that is
    not an emulator is refused; the gate's --serial is the only way onto a phone.
    """
    env = dict(environ)
    pinned = env.get("ANDROID_SERIAL")
    if pinned and not pinned.startswith("emulator-"):
        sys.exit(f"lock: ANDROID_SERIAL={pinned} is not an emulator; refusing (use tools/gate.py --serial for a phone)")
    if not pinned:
        env["ANDROID_SERIAL"] = emus[0] if emus else "emulator-5554"
    return env


def run_locked(command: list[str], label: str) -> int:
    """Run `command` while holding the emulator lock, pinned to an emulator; its exit code is ours."""
    if command and command[0] == "--":
        command = command[1:]
    if not command:
        sys.exit("lock: no command given (usage: device.py lock [--label NAME] -- <cmd> [args])")
    env = locked_env(dict(os.environ), emulators())
    with emulator_lock(label):
        proc = subprocess.Popen(command, env=env)
        while True:
            try:
                return proc.wait()
            except KeyboardInterrupt:
                pass  # the console sent Ctrl-C to the child as well; let it finish, then release


def main() -> None:
    # Labels carry glyphs (◆, →) the Windows console code page cannot print.
    sys.stdout.reconfigure(encoding="utf-8")
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = ap.add_subparsers(dest="cmd", required=True)
    sub.add_parser("up")
    sub.add_parser("down")
    sub.add_parser("which")
    sub.add_parser("install")
    sub.add_parser("launch")
    sub.add_parser("labels")
    p_shot = sub.add_parser("shot"); p_shot.add_argument("name")
    p_tap = sub.add_parser("tap"); p_tap.add_argument("needle"); p_tap.add_argument("--desc", action="store_true")
    p_lock = sub.add_parser("lock", help="run a command while holding the shared emulator lock")
    p_lock.add_argument("--label", default=f"device.py lock (pid {os.getpid()})")
    p_lock.add_argument("command", nargs=argparse.REMAINDER)
    args = ap.parse_args()

    if args.cmd == "up":
        print("target:", up())
        return
    if args.cmd == "down":
        serial = next((d for d in attached() if d.startswith("emulator-")), None)
        print("stopped" if serial and adb("emu", "kill", serial=serial) is not None else "no emulator running")
        return

    if args.cmd == "lock":
        sys.exit(run_locked(args.command, args.label))

    serial = target()
    if args.cmd == "which":
        print(serial, "| attached:", ", ".join(attached()))
    elif args.cmd == "install":
        if not APK.exists():
            sys.exit(f"{APK} missing; build first")
        age, behind = apk_age(APK)
        built = time.strftime("%Y-%m-%d %H:%M:%S", time.localtime(APK.stat().st_mtime))
        print(f"APK built {built} ({fmt_age(age)} ago)")
        if behind is not None:
            print(f"!! STALE: app/src/main has changes {fmt_age(behind)} newer than this APK; "
                  "run :app:assembleFossDebug first")
        print(adb("install", "-r", str(APK), serial=serial).strip().splitlines()[-1])
    elif args.cmd == "launch":
        wake(serial)
        adb("shell", "am", "force-stop", PKG, serial=serial)
        adb("shell", "am", "start", "-W", "-n", f"{PKG}/.MainActivity", serial=serial)
        time.sleep(6)
        print("crashes:", crashes(serial))
    elif args.cmd == "labels":
        print("\n".join(re.findall(r'text="([^"]+)"', dump(serial))))
    elif args.cmd == "shot":
        print(shot(serial, args.name))
    elif args.cmd == "tap":
        print("tapped" if tap(serial, args.needle, args.desc) else "not found")


if __name__ == "__main__":
    main()
