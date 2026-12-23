"""Photograph the scenes in tools/readme_images.html as the GitHub cover and the README images.

    python3 tools/social_preview.py            # every image, or name some: cover hero plan

Reads `.tmp/store-raw`, which `tools/store_shots.py grab` fills, so run it after a reshoot.
Needs Pillow and Chrome, Edge or Chromium (set CHROME to its path if it is not found).
"""
import base64
import io
import os
import re
import shutil
import subprocess
import sys
import tempfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
RAW = ROOT / ".tmp/store-raw"
IMAGES = ROOT / "docs/images"
ART = ROOT / "app/src/main/assets/exercise_art"
# scene: (file, width, height, width of the saved image)
SCENES = {
    "cover": ("social-preview.png", 1280, 640, 1280),
    "hero": ("readme-hero.webp", 1600, 1090, 2000),
    "plan": ("readme-plan.webp", 800, 900, 1000),
    "sets": ("readme-sets.webp", 800, 900, 1000),
    "recap": ("readme-recap.webp", 800, 900, 1000),
    "progress": ("readme-progress.webp", 800, 900, 1000),
}

# Drawings behind the cover's headline, repeated across a 10 by 5 grid.
WALL = """pull-up deadlift overhead-press push-up bench-press weighted-dip barbell-row back-squat front-lever
    handstand-push-up muscle-up lat-pulldown sumo-deadlift weighted-pull-up hammer-curl hanging-knee-raise
    ring-muscle-up lateral-raise front-squat arnold-press""".split()


def browser():
    candidates = [os.environ.get("CHROME")]
    candidates += [shutil.which(name) for name in ("google-chrome", "chromium", "chromium-browser", "chrome", "msedge")]
    candidates += [Path(os.environ[base]) / app for base in ("PROGRAMFILES", "PROGRAMFILES(X86)", "LOCALAPPDATA")
                   if base in os.environ
                   for app in ("Google/Chrome/Application/chrome.exe", "Microsoft/Edge/Application/msedge.exe")]
    candidates.append("/Applications/Google Chrome.app/Contents/MacOS/Google Chrome")
    for candidate in candidates:
        if candidate and Path(candidate).is_file():
            return str(candidate)
    sys.exit("no Chrome, Edge or Chromium found: set CHROME to its path")


def mark():
    """The app icon's pale mark, on transparent and trimmed."""
    icon = Image.open(ROOT / "fastlane/metadata/android/en-US/images/icon.png").convert("L")
    alpha = icon.point(lambda v: max(0, min(255, (v - 40) * 2)))
    image = Image.new("RGBA", icon.size, "#F1EFE8")
    image.putalpha(alpha)
    data = io.BytesIO()
    image.crop(alpha.getbbox()).save(data, "PNG")
    return "data:image/png;base64," + base64.b64encode(data.getvalue()).decode()


def drawing(name):
    """An exercise's viewBox and first pose: the file's second line, an x and y offset and then the path."""
    header, pose = (ART / f"own_{name}.paths").read_text().split("\n")[:2]
    x, y, path = pose.split(" ", 2)
    return " ".join(header.split()[1:5]), f'<path transform="translate({x} {y})" d="{path}"/>'


def wall():
    cells = []
    for row in range(5):
        for column in range(10):
            box, path = drawing(WALL[(row * 7 + column * 3) % len(WALL)])
            cells.append(f'<svg class="art wall" style="left:{column * 132 - 10}px;top:{row * 132 - 8}px" '
                         f'viewBox="{box}">{path}</svg>')
    return "".join(cells)


def fill(match):
    name = match[1]
    if name == "root":
        return ROOT.as_uri()
    if name == "mark":
        return mark()
    if name == "wall":
        return wall()
    capture = RAW / f"{name}.png"
    if not capture.exists():
        sys.exit(f"missing {capture.relative_to(ROOT)}: capture it with tools/store_shots.py grab {name}")
    return capture.as_uri()


def render(scene, page, folder, chrome):
    name, width, height, saved = SCENES[scene]
    shot = folder / f"{scene}.png"
    subprocess.run([chrome, "--headless=new", "--disable-gpu", "--hide-scrollbars", "--no-first-run",
                    "--allow-file-access-from-files", f"--user-data-dir={folder / scene}",
                    "--force-device-scale-factor=2", f"--window-size={width},{height}",
                    f"--screenshot={shot}", f"{page.as_uri()}#{scene}"],
                   check=True, capture_output=True, timeout=90)
    image = Image.open(shot).convert("RGB")
    assert image.size == (width * 2, height * 2), f"{scene} rendered at {image.size}"
    image = image.resize((saved, round(height * saved / width)), Image.Resampling.LANCZOS)
    output = IMAGES / name
    image.save(output, **({"optimize": True} if name.endswith(".png") else {"quality": 88, "method": 6}))
    return f"{name}: {image.width} x {image.height}, {output.stat().st_size:,} bytes"


def main(scenes):
    unknown = set(scenes) - set(SCENES)
    if unknown:
        sys.exit(f"unknown image {', '.join(sorted(unknown))}; one of {', '.join(SCENES)}")
    chrome = browser()
    html = re.sub(r"\{\{([\w-]+)\}\}", fill, (ROOT / "tools/readme_images.html").read_text(encoding="utf-8"))
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as temp:
        page = Path(temp) / "scenes.html"
        page.write_text(html, encoding="utf-8")
        with ThreadPoolExecutor(3) as pool:
            for line in pool.map(lambda scene: render(scene, page, Path(temp), chrome), scenes or SCENES):
                print(line)
    assert (IMAGES / "social-preview.png").stat().st_size < 1_000_000, "GitHub requires an image under 1 MB"


if __name__ == "__main__":
    main(sys.argv[1:])
