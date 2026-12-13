from stable_channel import manifest, require_upgrade
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest, hashlib


class StableChannelTest(unittest.TestCase):
    def test_channel_is_version_pinned_and_measured(self):
        with TemporaryDirectory() as folder:
            name = "LumiFloat-Stable-V0.5.10-Release.apk"
            path = Path(folder)
            (path / name).write_bytes(b'synthetic-bytes-only')
            result = manifest(path, "C666249/LumiFloat", "a"*40, "0.5.10", 22, "B"*64)
            self.assertEqual(result["sha256"], hashlib.sha256(b'synthetic-bytes-only').hexdigest())
            self.assertEqual(result["apkUrl"], f"https://github.com/C666249/LumiFloat/releases/download/v0.5.10/{name}")
            self.assertEqual(result["certSha256"], "b"*64)
            self.assertRaises(ValueError, manifest, path, "other/LumiFloat", "a"*40, "0.5.10", 22, "B"*64)

    def test_no_rollback_or_signer_drift(self):
        meta = dict(schema=1,repository="C666249/LumiFloat",channel="stable",sourceBranch="main",
                    versionCode=22,versionName="0.5.10",packageName="com.lumi.floatstudy",certSha256="b"*64)
        old = dict(meta,versionName="0.5.9",versionCode=21)
        require_upgrade(meta,old)
        for earlier in [meta,dict(old,versionCode=23),dict(old,versionName="0.5.11"),
                        dict(old,certSha256="c"*64),dict(old,channel="beta")]:
            self.assertRaises(ValueError,require_upgrade,meta,earlier)


if __name__ == '__main__':
    unittest.main()
