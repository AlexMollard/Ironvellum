"""Reshoot the store screenshots: seed a fictional lifter, capture the emulator, frame the captures.

    python3 tools/device.py lock --label shots -- python3 tools/store_shots.py seed [--theme LIGHT]
    python3 tools/device.py lock --label shots -- python3 tools/store_shots.py grab 01-today
    python3 tools/store_shots.py frame            # every capture in .tmp/store-raw, or name some

`seed` REPLACES all training data in the installed debug app, so it runs on an emulator only. The history is
dated back from today and today is always a planned workout. Drive the app to each screen by hand between grabs.
`frame` needs Pillow and overwrites the images in place: see docs/RELEASE_CHECKLIST.md on never renaming them.
"""
import argparse
import json
import os
import subprocess
import sys
import time
from datetime import date, datetime, timedelta
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RAW = ROOT / ".tmp/store-raw"
STORE = ROOT / "fastlane/metadata/android/en-US/images/phoneScreenshots"
PACKAGE = "com.ironvellum.app"
WEEKS = 10

CAPTIONS = {
    "01-today": ("Your week, planned", "A full-body plan, today's workout ready to start"),
    "02-live-workout": ("Log sets in one tap", "Top set, back-offs, rest timer and effort"),
    "03-sets-sheet": ("Sets your way", "Straight, top set with back-offs, drops or custom"),
    "04-finish": ("Every set counts", "XP, bonuses and new PRs when you finish"),
    "05-lift-progress": ("Watch strength climb", "Records and charts for every lift"),
    "06-deeds": ("Milestones to chase", "Deeds, titles and levels as you train"),
    "07-plan-builder": ("Plans built on effort", "Hard sets per muscle, spaced for recovery"),
    "08-veil": ("Rewards while you rest", "Optional: collect relics in the Veil"),
    "09-weekly-recap": ("Your week, in review", "Volume, PRs and time, against last week"),
    "10-widgets": ("On your home screen", "Your workout and streak, at a glance"),
    "11-light": ("Light or dark", "Pick a theme, or follow your phone"),
    "12-progress-photos": ("Progress photos", "Weekly poses side by side, kept on your phone"),
    "13-languages": ("Speaks your language",
                     "Spanish, German, French, Portuguese,\nJapanese, Korean and Chinese"),
}

# Captured for the README and GitHub cover (tools/social_preview.py), never framed for the store.
README_ONLY = ("14-live-workout-tall",)

# (exercise, sets, reps, kg in the first week, kg added a week, set scheme). None is a bodyweight move.
BACKOFF = "t=top_backoff;tr=4-6;rir=0-1;bo=3;br=6-8;bp=10;rt=180"
ROUTINES = {
    1: ("Full Body A", [
        ("Back Squat", 4, 5, 70, 2.5, None), ("Bench Press", 4, 5, 55, 1.25, None),
        ("Barbell Row", 4, 8, 50, 1.25, None), ("Lateral Raise", 3, 12, 6, 0.5, None),
        ("Hanging Knee Raise", 3, 10, None, 0, None)]),
    2: ("Full Body B", [
        ("Back Squat", 4, 5, 72.5, 2.5, BACKOFF), ("Overhead Press", 4, 5, 32.5, 1.25, None),
        ("Lat Pulldown", 4, 8, 47.5, 1.25, None), ("Deadlift", 3, 5, 92.5, 2.5, None),
        ("Standing Calf Raise", 3, 10, 80, 2.5, None)]),
    3: ("Full Body C", [
        ("Front Squat", 4, 5, 50, 2.5, None), ("Bench Press", 4, 5, 55, 1.25, None),
        ("Barbell Row", 4, 8, 50, 1.25, None), ("Seated Leg Curl", 3, 10, 32.5, 1.25, None),
        ("Hammer Curl", 3, 12, 10, 0.5, None)]),
}
# Days from today to each routine's planned day: B today, C in two days, A in five.
OFFSETS = {2: 0, 3: 2, 1: 5}
RELICS = [
    ("iron.band", 1.13), ("iron.crown", 1.62), ("iron.chain", 1.28), ("vigil.bell", 1.11), ("vigil.seal", 1.09),
    ("vigil.key", 1.24), ("craft.quill", 1.3), ("craft.seal", 1.08), ("return.lantern", 1.12), ("return.gate", 1.22),
]


def ms(day, hour, minute):
    return int(datetime(day.year, day.month, day.day, hour, minute).timestamp() * 1000)


def rounded(kg, step=2.5):
    return round(kg / step) * step


def archive(today, theme):
    presets, sessions = [], []
    for pid, (name, lifts) in ROUTINES.items():
        weekday = (today + timedelta(days=OFFSETS[pid])).isoweekday()
        entries = []
        for i, (lift, sets, reps, start, gain, scheme) in enumerate(lifts):
            entry = {"exerciseId": 0, "exerciseName": lift, "targetSets": sets, "targetReps": reps, "position": i,
                     "targetWeightKg": None if start is None else rounded(start + gain * WEEKS), "modifiers": ""}
            if scheme:
                entry["setScheme"] = scheme
            entries.append(entry)
        presets.append({"id": pid, "name": name, "note": "", "scheduledDay": weekday, "scheduledDays": [weekday],
                        "entries": entries})
    # Every planned day of the last WEEKS weeks, oldest first.
    days = sorted((today + timedelta(days=OFFSETS[pid] - 7 * back), pid)
                  for pid in ROUTINES for back in range(1, WEEKS + 1))
    set_id = 0
    for sid, (day, pid) in enumerate(days, 1):
        name, lifts = ROUTINES[pid]
        week = (day - days[0][0]).days / 7
        sets = []
        for pos, (lift, count, reps, start, gain, _) in enumerate(lifts):
            # Real progress is not a straight line: a rep more or less, and a lighter week in the middle.
            wobble = (sid * 7 + pos * 3) % 3 - 1
            kg = None if start is None else rounded(start + gain * week - (gain * 2 if int(week) == 5 else 0))
            for index in range(count):
                set_id += 1
                sets.append({
                    "id": set_id, "exerciseId": 0, "exerciseName": lift, "exercisePosition": pos, "setIndex": index,
                    "reps": max(1, reps + wobble - (1 if index == count - 1 else 0)), "weightKg": kg,
                    "durationSec": None, "distanceM": None, "grade": None, "modifiers": "", "done": True,
                    "rpe": 8 if index < count - 1 else 9,
                })
        start_ms = ms(day, 18, 5 + sid % 4 * 5)
        sessions.append({"id": sid, "presetId": pid, "label": name, "startedAtMs": start_ms,
                         "completedAtMs": start_ms + (54 + sid * 5 % 11) * 60000, "xpAwarded": 215 + sid * 13 % 60,
                         "strengthScore": 0, "title": "", "note": "", "privateNote": "", "sets": sets})
    first = days[0][0]
    now = int(time.time() * 1000)
    appearance = {"theme": f"s:{theme}", "themedNames": "b:false"}
    seen = ["welcome_seen", "preferences_seen", "veil_intro_seen", "veil_terms_seen", "dismissed",
            "term_seen_rank_titles", "term_seen_bmi_ffmi", "term_seen_deeds", "term_seen_skill_tiers"]
    return {
        "formatVersion": 20, "exportedAtMs": now,
        "profile": {"name": "Rowan", "totalXp": 9720, "currentTitleId": "unrelenting_watch", "heightCm": 178.0,
                    "sex": "MALE", "inkStyle": False},
        "trainingMode": "STRENGTH",
        "presets": presets,
        "programs": [{"id": 1, "name": "Full body", "active": True, "presetIds": list(ROUTINES)}],
        "sessions": sessions,
        "stats": [{"takenAtMs": ms(first + timedelta(weeks=w), 7, 30), "weightKg": round(76.4 + w * 0.2, 1),
                   "heightCm": 178.0, "bodyFatPct": None} for w in range(WEEKS)],
        "titles": [{"titleId": "unrelenting_watch", "unlockedAtMs": ms(today - timedelta(days=6), 19, 0)}],
        "skills": [], "healthDays": [], "measurements": [], "photos": [], "exercises": [],
        "idle": {"essence": 4120, "shadows": 60, "relicMultiplier": 1.0,
                 "lastCollectedAtMs": now - 2 * 3600000, "lifetimeEssence": 26500},
        "gacha": {"rolls": 0, "equippedFrame": None, "figureStreak": 0, "rollLevelMark": 14, "relicPity": 1,
                  "drawsSpent": 24, "offeringsMade": 0, "veilGrantVersion": 99},
        "crestFrames": [],
        "relics": [{"name": rid, "multiplier": m, "drawnAtMs": ms(first + timedelta(days=6 * i), 20, 0),
                    "relicId": rid, "refinements": 0} for i, (rid, m) in enumerate(RELICS)],
        "settingsVersion": 1,
        "settings": {"appearance": appearance, "onboarding": {key: "b:true" for key in seen} | {"sex_unset": "b:false"},
                     "program_answers": {"fullGym": "b:true", "daysPerWeek": "i:3"}},
    }


def adb(*args, **kwargs):
    # The same pin device.py applies, and its refusal: this must never reach a phone.
    serial = os.environ.get("ANDROID_SERIAL", "emulator-5554")
    if not serial.startswith("emulator-"):
        sys.exit(f"refusing {serial}: store screenshots come from an emulator, and seeding deletes training data")
    sys.path.insert(0, str(ROOT / "tools"))
    import device
    return subprocess.run([device.ADB, "-s", serial, *args], check=True, **kwargs)


def seed(theme):
    payload = json.dumps(archive(date.today(), theme)).encode()
    adb("shell", "am", "force-stop", PACKAGE)
    adb("shell", "run-as", PACKAGE, "sh", "-c", "'mkdir -p files && cat > files/demo.json'", input=payload)
    adb("logcat", "-c")
    adb("shell", "am", "broadcast", "-n", f"{PACKAGE}/{PACKAGE}.debug.DemoSeedReceiver", "-a", "seed",
        stdout=subprocess.DEVNULL)
    for _ in range(40):
        log = adb("logcat", "-d", "-s", "DemoSeed", capture_output=True, text=True).stdout
        if "seed failed" in log:
            sys.exit(log)
        if "seeded" in log:
            print(log.strip().splitlines()[-1])
            break
        time.sleep(1)
    else:
        sys.exit("the app never reported the seed; is a debug build installed?")
    adb("shell", "am", "force-stop", PACKAGE)
    # A clean status bar: 9:30, full battery, no notifications.
    adb("shell", "settings", "put", "global", "sysui_demo_allowed", "1")
    for command in ("exit", "enter", "clock -e hhmm 0930", "battery -e level 100 -e plugged false",
                    "notifications -e visible false"):
        adb("shell", f"am broadcast -a com.android.systemui.demo -e command {command}", stdout=subprocess.DEVNULL)


def grab(name):
    if name not in (*CAPTIONS, *README_ONLY):
        sys.exit(f"unknown shot {name}; one of {', '.join((*CAPTIONS, *README_ONLY))}")
    RAW.mkdir(parents=True, exist_ok=True)
    png = adb("exec-out", "screencap", "-p", capture_output=True).stdout
    (RAW / f"{name}.png").write_bytes(png)
    print(f"{name}: {len(png):,} bytes")


def frame(names):
    from PIL import Image, ImageDraw, ImageFont

    left, top, width, size = 82, 382, 916, (1080, 1920)
    page, ink, muted, border = "#121211", "#F2F2EE", "#A3A099", "#41413D"

    def font(weight, points):
        return ImageFont.truetype(str(ROOT / f"app/src/main/res/font/chakra_petch_{weight}.ttf"), points)

    for name in names or [n for n in CAPTIONS if (RAW / f"{n}.png").exists()]:
        shot = Image.open(RAW / f"{name}.png").convert("RGB")
        shot = shot.resize((width, round(shot.height * width / shot.width)), Image.Resampling.LANCZOS)
        shot = shot.crop((0, 0, width, size[1] - top))
        canvas = Image.new("RGB", size, page)
        draw = ImageDraw.Draw(canvas)
        title, subtitle = CAPTIONS[name]
        draw.text((540, 150), title, font=font("bold", 84), fill=ink, anchor="mm")
        draw.multiline_text((540, 270), subtitle, font=font("medium", 38), fill=muted, anchor="mm", align="center")
        # The card runs off the bottom edge, so only its top corners are round.
        draw.rounded_rectangle((left - 1, top - 1, left + width, size[1] + 60), radius=29, fill=border)
        mask = Image.new("L", shot.size, 0)
        ImageDraw.Draw(mask).rounded_rectangle((0, 0, width - 1, shot.height + 60), radius=28, fill=255)
        canvas.paste(shot, (left, top), mask)
        fade = Image.new("L", (1, size[1]), 0)
        for y in range(size[1] - 90, size[1]):
            fade.putpixel((0, y), round(255 * (y - size[1] + 90) / 90))
        canvas.paste(Image.new("RGB", size, page), (0, 0), fade.resize(size))
        canvas.save(STORE / f"{name}.png", optimize=True)
        print(f"framed {name}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    commands = parser.add_subparsers(dest="command", required=True)
    commands.add_parser("seed").add_argument("--theme", default="DARK", help="a ThemeMode name, such as LIGHT")
    commands.add_parser("grab").add_argument("name")
    commands.add_parser("frame").add_argument("names", nargs="*")
    args = parser.parse_args()
    if args.command == "seed":
        seed(args.theme)
    elif args.command == "grab":
        grab(args.name)
    else:
        frame(args.names)
