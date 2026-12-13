"""Generate the manifest only for a verified, immutable Stable asset. No private values."""
import argparse
import hashlib
import json
from pathlib import Path
import re


def version_key(value):
    if not re.fullmatch(r"(?:0|[1-9]\d{0,7})(?:\.(?:0|[1-9]\d{0,7})){2}", value):
        raise ValueError("A canonical MAJOR.MINOR.PATCH is required")
    return tuple(map(int, value.split(".")))


def manifest(folder, repo, source, version, code, cert):
    version_key(version)
    if repo != "C666249/LumiFloat" or not re.fullmatch("[0-9a-f]{40}", source):
        raise ValueError("Unexpected repository or invalid commit")
    if not 0 < code <= 2147483647 or not re.fullmatch("[a-fA-F0-9]{64}", cert):
        raise ValueError("Invalid version code or signer fingerprint")
    tag = f"v{version}"
    apk = folder / f"LumiFloat-Stable-V{version}-Release.apk"
    if not 0 < apk.stat().st_size <= 250 * 1024 * 1024:
        raise ValueError("Invalid APK size")
    with apk.open('rb') as stream:
        checksum = hashlib.sha256()
        for data in iter(lambda: stream.read(65536), b''):
            checksum.update(data)
    return dict(schema=1, repository=repo, channel="stable", packageName="com.lumi.floatstudy",
                sourceBranch="main", sourceCommit=source, tag=tag, versionName=version,
                versionCode=code, certSha256=cert.lower(), sha256=checksum.hexdigest(),
                size=apk.stat().st_size,
                apkUrl=f"https://github.com/{repo}/releases/download/{tag}/{apk.name}")


def require_upgrade(new, prior):
    for key in ("schema", "repository", "packageName", "sourceBranch", "channel", "certSha256"):
        if prior[key] != new[key]:
            raise ValueError("Previous Stable identity mismatch")
    if prior["versionCode"] >= new["versionCode"] or version_key(prior["versionName"]) >= version_key(new["versionName"]):
        raise ValueError("Already published or non-increasing version")


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("folder", type=Path)
    parser.add_argument("repository")
    parser.add_argument("commit")
    parser.add_argument("version")
    parser.add_argument("code", type=int)
    parser.add_argument("cert")
    parser.add_argument("--previous", type=Path)
    args = parser.parse_args()
    current = manifest(args.folder, args.repository, args.commit, args.version, args.code, args.cert)
    if args.previous:
        require_upgrade(current, json.loads(args.previous.read_text()))
    (args.folder / "stable-update.json").write_text(json.dumps(current, sort_keys=True, indent=2) + "\n")
