from stable_channel import manifest, require_upgrade, read_pin, unsigned
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest, hashlib


class StableChannelTest(unittest.TestCase):
    def test_channel_is_version_pinned_and_measured(self):
        with TemporaryDirectory() as folder:
            name = "LumiFloat-Stable-V0.5.10-Release.apk"
            path = Path(folder)
            (path / name).write_bytes(b'synthetic-bytes-only')
            result = manifest(path, "C666249/LumiFloat", "a"*40, "0.5.10", 22, read_pin().upper())
            self.assertEqual(result["sha256"], hashlib.sha256(b'synthetic-bytes-only').hexdigest())
            self.assertEqual(result["apkUrl"], f"https://github.com/C666249/LumiFloat/releases/download/v0.5.10/{name}")
            self.assertEqual(result["certSha256"], read_pin())
            self.assertRaises(ValueError, manifest, path, "other/LumiFloat", "a"*40, "0.5.10", 22, read_pin().upper())

    def test_no_rollback_or_signer_drift(self):
        meta = dict(schema=1,repository="C666249/LumiFloat",channel="stable",sourceBranch="main",
                    versionCode=23,versionName="0.5.11",packageName="com.lumi.floatstudy",certSha256=read_pin())
        old = dict(meta,versionName="0.5.10",versionCode=22)
        require_upgrade(meta,old)
        for earlier in [meta,dict(old,versionCode=23),dict(old,versionName="0.5.11"),
                        dict(old,certSha256="c"*64),dict(old,channel="beta")]:
            self.assertRaises(ValueError,require_upgrade,meta,earlier)


    def test_bootstrap_identity_and_pin_are_strict(self):
        with TemporaryDirectory() as folder:
            path = Path(folder)
            for v,c,cert in (("0.5.9",21,read_pin()), ("0.5.10",23,read_pin()),
                             ("0.5.11",22,read_pin()), ("0.5.10",22,"d"*64)):
                (path/f"LumiFloat-Stable-V{v}-Release.apk").write_bytes(b"fixture")
                self.assertRaises(ValueError,manifest,path,"C666249/LumiFloat","a"*40,v,c,cert)
            bad = path/"pin"
            bad.write_text(read_pin()+"\n"+"0"*64+"\n")
            self.assertRaises(ValueError,read_pin,bad)


    def test_unsigned_binds_main_build_and_rejects_debug(self):
        with TemporaryDirectory() as folder:
            path = Path(folder)
            apk = path/"LumiFloat-Stable-V0.5.10-UNSIGNED-CANDIDATE.apk"
            apk.write_bytes(b"exercise")
            info = "package: name='com.lumi.floatstudy' versionCode='22' versionName='0.5.10'"
            def record(badging, qa="21"):
                return unsigned(path,"C666249/LumiFloat","a"*40,badging,qa,"22","1")
            candidate=record(info)
            self.assertEqual(candidate["sha256"], hashlib.sha256(apk.read_bytes()).hexdigest())
            self.assertEqual(candidate["expectedCertSha256"],read_pin())
            self.assertNotIn("apkUrl",candidate)
            self.assertRaises(ValueError,record,info+"\napplication-debuggable")
            self.assertRaises(ValueError,record,info.replace("floatstudy","floatstudy.beta"))
            self.assertRaises(ValueError,record,info,"0")


if __name__ == '__main__':
    unittest.main()
