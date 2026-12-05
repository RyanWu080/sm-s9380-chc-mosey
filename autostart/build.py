"""Build the SM-S9380 CZJ1 MMRS module from extracted TGY firmware."""
import argparse
import hashlib
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo

sources = Path(__file__).resolve().parent
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("inputs", type=Path, help="parent of vendor_a, product_a, system_ext_a; or v0.1 ZIP directory")
parser.add_argument("output", type=Path)
args = parser.parse_args()

def donor_source(destination):
    if destination == "initrc/mosey.rc":
        return Path("vendor_a/etc/init/mosey.rc")
    _, partition, path = destination.split("/", 2)
    return Path(partition + "_a") / path

manifest = (sources / "firmware.sha256").read_text().splitlines()
legacy = args.inputs / "SM-S9380-CHC-CZJ1-Mosey-MMRS-v0.1.zip"
files = {}
if legacy.is_file():
    with ZipFile(legacy) as archive:
        for line in manifest:
            _, name = line.split()
            files[name] = archive.read(name)
else:
    for line in manifest:
        _, name = line.split()
        files[name] = (args.inputs / donor_source(name)).read_bytes()

for line in manifest:
    digest, name = line.split()
    if hashlib.sha256(files[name]).hexdigest() != digest:
        raise ValueError(f"Firmware SHA-256 mismatch: {name}")

for name in ("module.prop", "customize.sh", "mosey-start.c", "mosey-start", "launch-session.sh", "boot-completed.sh", "autostart.sh"):
    files[name] = (sources / name).read_bytes()

for name in ("mosey-start", "launch-session.sh", "boot-completed.sh", "autostart.sh"):
    manifest.append(f"{hashlib.sha256(files[name]).hexdigest()}  {name}")
files["payload.sha256"] = ("\n".join(manifest) + "\n").encode()

args.output.mkdir(parents=True, exist_ok=True)
target = args.output / "SM-S9380-CHC-CZJ1-Mosey-MMRS-v1.0.0.zip"
with ZipFile(target, "w") as archive:
    for name, data in sorted(files.items()):
        entry = ZipInfo(name)
        entry.create_system = 3
        entry.external_attr = 0o100644 << 16
        archive.writestr(entry, data, compress_type=ZIP_DEFLATED)
with ZipFile(target) as archive:
    if archive.testzip() or any(archive.read(name) != data for name, data in files.items()):
        raise ValueError("Output verification failed")
print(hashlib.sha256(target.read_bytes()).hexdigest(), target.name)
