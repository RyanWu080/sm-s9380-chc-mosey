"""Build the SM-S9380 CHC MMRS module from extracted TGY firmware."""
import argparse
import hashlib
import re
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo

sources = Path(__file__).resolve().parent
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("inputs", type=Path, help="parent of vendor_a, product_a, system_ext_a; or a directory containing the original v1.0.0 or v0.1 ZIP")
parser.add_argument("output", type=Path)
parser.add_argument("--launcher", type=Path, default=sources / "mosey-start",
                    help="freshly compiled ARM64 launcher (default: repository copy)")
parser.add_argument("--tag", help="require this release tag to match module.prop")
args = parser.parse_args()

metadata = (sources / "module.prop").read_bytes()
versions = re.findall(r"^version=(.*)$", metadata.decode(), re.M)
if len(versions) != 1 or not re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+", versions[0]):
    parser.error("module.prop must contain exactly one version=X.Y.Z")
tag = "v" + versions[0]
if args.tag is not None and args.tag != tag:
    parser.error(f"Expected tag {tag} from module.prop, got {args.tag!r}")

def donor_source(destination):
    if destination == "initrc/mosey.rc":
        return Path("vendor_a/etc/init/mosey.rc")
    _, partition, path = destination.split("/", 2)
    return Path(partition + "_a") / path

manifest = (sources / "firmware.sha256").read_text().splitlines()
legacy = args.inputs / "SM-S9380-CHC-CZJ1-Mosey-MMRS-v1.0.0.zip"
if not legacy.is_file():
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

# Preserve both stock binaries. Only the daemon gets the absolute dlopen path.
# The stock init service lacks this private mount, so use the boot hook alone.
files.pop("initrc/mosey.rc")
files["lib64/libmosey_daemon_ffi.so"] = files.pop("system/vendor/lib64/libmosey_daemon_ffi.so")
if any(name.startswith(("system/vendor/lib64/", "initrc/")) for name in files):
    raise ValueError("Unexpected global library or init service")

files["module.prop"] = metadata
files["mosey-start"] = args.launcher.read_bytes()
for name in ("customize.sh", "private-start.sh", "mosey-start.c", "launch-session.sh", "boot-completed.sh", "autostart.sh"):
    files[name] = (sources / name).read_bytes()

manifest = [f"{hashlib.sha256(data).hexdigest()}  {name}"
            for name, data in sorted(files.items()) if name != "customize.sh"]
files["payload.sha256"] = ("\n".join(manifest) + "\n").encode()

args.output.mkdir(parents=True, exist_ok=True)
target = args.output / f"SM-S9380-CHC-Mosey-MMRS-{tag}.zip"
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
