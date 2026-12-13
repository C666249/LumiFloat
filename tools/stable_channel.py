"""Generate the manifest only for a verified, immutable Stable asset. No private values."""
import argparse
import hashlib
import json
from pathlib import Path
import re


FIRST_VERSION, FIRST_CODE = "0.5.10", 22
PIN = Path(__file__).resolve().parents[1] / "signing" / "STABLE_CERT_SHA256"


def read_pin(path=PIN):
    value = path.read_text(encoding="ascii")
    if not re.fullmatch(r"[a-f0-9]{64}\n?", value):
        raise ValueError("Missing or malformed public Stable signer fingerprint")
    return value.rstrip("\n")


def version_key(value):
    if not re.fullmatch(r"(?:0|[1-9]\d{0,7})(?:\.(?:0|[1-9]\d{0,7})){2}", value):
        raise ValueError("A canonical MAJOR.MINOR.PATCH is required")
    return tuple(map(int, value.split(".")))


def check_identity(repo, source, version, code, cert):
    if (version_key(version) < version_key(FIRST_VERSION) or code < FIRST_CODE or
            (version == FIRST_VERSION) != (code == FIRST_CODE)):
        raise ValueError("Stable starts with 0.5.10 / 22; later versions must increase both fields")
    if cert.lower() != read_pin():
        raise ValueError("Certificate does not match the public Stable pin")
    if repo != "C666249/LumiFloat" or not re.fullmatch("[0-9a-f]{40}", source):
        raise ValueError("Unexpected repository or invalid commit")
    if not 0 < code <= 2147483647 or not re.fullmatch("[a-fA-F0-9]{64}", cert):
        raise ValueError("Invalid version code or signer fingerprint")


def checksum(apk):
    if not 0 < apk.stat().st_size <= 250 * 1024 * 1024:
        raise ValueError("Invalid APK size")
    with apk.open('rb') as stream:
        dig = hashlib.sha256()
        for data in iter(lambda: stream.read(65536), b''):
            dig.update(data)
    return dig.hexdigest()



def unsigned(folder, repo, source, badging, qa_run, build_run, attempt):
    if any(not re.fullmatch("[1-9][0-9]*", value) for value in (qa_run,build_run,attempt)):
        raise ValueError("Invalid run metadata")
    info = re.match(r"package: name='com\.lumi\.floatstudy' versionCode='([0-9]+)' versionName='([^']+)'", badging)
    if not info or any(line.startswith("application-debuggable") for line in badging.splitlines()):
        raise ValueError("Not a release variant for LumiFloat")
    code, version = int(info[1]), info[2]
    check_identity(repo, source, version, code, read_pin())
    apk = folder / f"LumiFloat-Stable-V{version}-UNSIGNED-CANDIDATE.apk"
    return dict(schema=1,kind="unsigned-candidate",sourceBranch="main",sourceCommit=source,
                repository=repo, packageName="com.lumi.floatstudy",versionName=version,versionCode=code,
                apk=apk.name,size=apk.stat().st_size,sha256=checksum(apk),expectedCertSha256=read_pin(),
                androidQaRun=int(qa_run),buildRun=int(build_run),buildAttempt=int(attempt))


def manifest(folder, repo, source, version, code, cert):
    check_identity(repo, source, version, code, cert)
    tag = f"v{version}"
    apk = folder / f"LumiFloat-Stable-V{version}-Release.apk"
    return dict(schema=1, repository=repo, channel="stable", packageName="com.lumi.floatstudy",
                sourceBranch="main", sourceCommit=source, tag=tag, versionName=version,
                versionCode=code, certSha256=cert.lower(), sha256=checksum(apk),
                size=apk.stat().st_size,
                apkUrl=f"https://github.com/{repo}/releases/download/{tag}/{apk.name}")


def require_upgrade(new, prior):
    if new["certSha256"] != read_pin() or prior["versionCode"] < FIRST_CODE or (
            version_key(prior["versionName"]) < version_key(FIRST_VERSION)):
        raise ValueError("Not a member of the pinned Stable line")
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
    parser.add_argument("version",nargs="?")
    parser.add_argument("code",type=int,nargs="?")
    parser.add_argument("cert",nargs="?")
    parser.add_argument("--unsigned",nargs=4,metavar=("BADGING","QA_RUN","BUILD_RUN","ATTEMPT"))
    parser.add_argument("--previous", type=Path)
    args = parser.parse_args()
    if args.unsigned:
        if any(v is not None for v in (args.version,args.code,args.cert,args.previous)):
            parser.error("Do not mix candidate and signed fields")
        path, qa, run, attempt = args.unsigned
        doc = unsigned(args.folder,args.repository,args.commit,Path(path).read_text(),qa,run,attempt)
        (args.folder/"candidate.json").write_text(json.dumps(doc,sort_keys=True,indent=2)+"\n")
        raise SystemExit(0)
    if not (args.version and args.code and args.cert):
        parser.error("Signed manifest requires version, code, and verified certificate")
    current = manifest(args.folder, args.repository, args.commit, args.version, args.code, args.cert)
    if args.previous:
        require_upgrade(current, json.loads(args.previous.read_text()))
    (args.folder / "stable-update.json").write_text(json.dumps(current, sort_keys=True, indent=2) + "\n")
