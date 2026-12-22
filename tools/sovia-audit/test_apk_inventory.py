import tempfile
import unittest
import zipfile
from pathlib import Path
from apk_inventory import collect

class InventoryTest(unittest.TestCase):
    def test_collects_abi_and_does_not_clear_components(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            apk = root / "test.apk"
            deps = root / "deps.txt"
            deps.write_text("org.jellyfin.media3:media3-ffmpeg-decoder:1.6.1+2\n")
            with zipfile.ZipFile(apk, "w") as archive:
                archive.writestr("lib/arm64-v8a/libexample.so", b"native")
                archive.writestr("META-INF/LICENSE.txt", "notice")
            report = collect(apk, deps, "test")
            self.assertEqual(report["clearance"], "NOT_ESTABLISHED")
            self.assertEqual(report["native_libraries"][0]["abi"], "arm64-v8a")
            self.assertEqual(report["native_libraries"][0]["bytes"], 6)
            self.assertIn("META-INF/LICENSE.txt", report["notice_entry_names"])
            self.assertTrue(next(x for x in report["dependency_review"] if x["term"] == "ffmpeg")["matches"])

if __name__ == "__main__":
    unittest.main()
