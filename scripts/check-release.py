"""Check the exact workout files packaged in both Android release formats."""
import json
from pathlib import Path
from zipfile import ZipFile

root = Path(__file__).resolve().parents[1]
outputs = root / "app/build/outputs"
files = {name: root / "app/src/main/assets" / name
         for name in ("privacy.html", "coach.glb", "squat.vert", "squat.frag")}
for day in ("1", "3", "5"):
    folder = root / "exercises" / day
    data = folder / "exercises.json"
    files[f"{day}/exercises.json"] = data
    exercises = json.loads(data.read_text(encoding="utf-8"))
    assert len(exercises) == 6, day
    for item in exercises:
        assert item["d_name"].strip() and int(item["number_repetitions"]) > 0
        assert int(item["number_approaches"]) == 3
        picture = item["image_path"]
        files[f"{day}/{picture}"] = folder / picture

for path, prefix in [("apk/release/app-release-unsigned.apk", "assets/"),
                     ("bundle/release/app-release.aab", "base/assets/")]:
    with ZipFile(outputs / path) as archive:
        assert archive.testzip() is None
        for name, source in files.items():
            assert archive.read(prefix + name) == source.read_bytes(), name
        print(f"{path}: {len(files)} files verified")

with ZipFile(outputs / "bundle/release/app-release.aab") as bundle:
    mapping = bundle.read("BUNDLE-METADATA/com.android.tools.build.obfuscation/proguard.map")
    assert mapping and mapping == (outputs / "mapping/release/mapping.txt").read_bytes()
    print("R8 mapping verified")
