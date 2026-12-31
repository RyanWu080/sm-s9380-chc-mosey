"""Build the experimental module using an Android SDK and a local JDK."""

import argparse
import hashlib
import os
from pathlib import Path
import secrets
import shutil
import subprocess
import tempfile
import zipfile


PROJECT = Path(__file__).resolve().parent
API_HASH = "f48c635f1c7469fdec0e00ad2ea0b7a6b2f5b55065784a35b7ca3a84615e8e25"


def run(*args, **options):
    subprocess.run([str(arg) for arg in args], check=True, **options)


def sign(work, tools, jdk, key_dir):
    key_dir.mkdir(mode=0o700, parents=True, exist_ok=True)
    key = key_dir / "sharelive-coexist.p12"
    password_file = key_dir / "sharelive-coexist.pass"
    if key.exists() and not password_file.exists():
        raise RuntimeError("Existing signing key has no password file")
    if not password_file.exists():
        with password_file.open("x", encoding="ascii") as output:
            output.write(secrets.token_urlsafe(36))
        password_file.chmod(0o600)
    env = dict(os.environ, COEXIST_SIGN_PASS=password_file.read_text(encoding="ascii").strip())
    if not key.exists():
        run(jdk / "keytool", "-genkeypair", "-storetype", "PKCS12", "-keystore", key,
            "-storepass:env", "COEXIST_SIGN_PASS", "-alias", "coexist", "-keyalg", "RSA",
            "-keysize", "3072", "-validity", "10000", "-dname", "CN=ShareLive Coexist Test", env=env)
        key.chmod(0o600)
    signer = [jdk / "java", "-jar", tools / "lib/apksigner.jar"]
    run(*signer, "sign", "--ks", key, "--ks-pass", "env:COEXIST_SIGN_PASS",
        "--out", "signed.apk", "aligned.apk", cwd=work, env=env)
    run(*signer, "verify", "--verbose", "--print-certs", "signed.apk", cwd=work)


def build(args):
    project = PROJECT.parent / "sharelive-windows" if args.windows_only else PROJECT
    jdk = args.jdk.resolve() / "bin"
    tools = args.sdk.resolve() / "build-tools/36.0.0"
    android = args.sdk.resolve() / "platforms/android-36/android.jar"
    if hashlib.sha256(args.api.read_bytes()).hexdigest() != API_HASH:
        raise ValueError("Unexpected Xposed API 82 jar")
    with tempfile.TemporaryDirectory(prefix="sharelive-") as temp:
        work = Path(temp)
        for folder in ("assets", "res", "src"):
            shutil.copytree(project / folder, work / folder)
        shutil.copyfile(project / "AndroidManifest.xml", work / "AndroidManifest.xml")
        shutil.copyfile(args.api, work / "api.jar")
        sources = sorted(path.relative_to(work) for path in (work / "src").glob("*.java"))
        run(jdk / "javac", "--release", "8", "-encoding", "UTF-8", "-d", "classes",
            "-classpath", os.pathsep.join([str(android), "api.jar"]), *sources, cwd=work)
        classes = sorted(path.relative_to(work) for path in (work / "classes").rglob("*.class"))
        run(jdk / "java", "-cp", tools / "lib/d8.jar", "com.android.tools.r8.D8",
            "--release", "--min-api", "28", "--lib", android, "--classpath", "api.jar",
            "--output", "dex.zip", *classes, cwd=work)
        run(tools / "aapt2", "compile", "--dir", "res", "-o", "resources.zip", cwd=work)
        run(tools / "aapt2", "link", "-I", android, "--manifest", "AndroidManifest.xml",
            "-A", "assets", "-o", "unsigned.apk", "resources.zip", cwd=work)
        with zipfile.ZipFile(work / "dex.zip") as dex, zipfile.ZipFile(work / "unsigned.apk", "a") as apk:
            apk.writestr("classes.dex", dex.read("classes.dex"), compress_type=zipfile.ZIP_DEFLATED)
        run(tools / "zipalign", "-f", "4", "unsigned.apk", "aligned.apk", cwd=work)
        sign(work, tools, jdk, args.keys.resolve())
        run(tools / "zipalign", "-c", "4", "signed.apk", cwd=work)
        args.out.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(work / "signed.apk", args.out)
        print(args.out, hashlib.sha256(args.out.read_bytes()).hexdigest())


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    for name in ("sdk", "jdk", "api", "out"):
        parser.add_argument("--" + name, required=True, type=Path)
    parser.add_argument("--keys", type=Path, default=Path.home() / ".android/sharelive-coexist")
    parser.add_argument("--windows-only", action="store_true", help="Build the standalone global Quick Share module")
    build(parser.parse_args())
