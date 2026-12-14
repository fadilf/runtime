"""Dependency-free offline/privacy checks, including an optional merged manifest.

Run with: python3 -m unittest discover -s tests -v
Set RUNTIME_MERGED_MANIFEST to also inspect an Android build's merged manifest.
"""
from pathlib import Path
import os
import re
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
ANDROID = "{http://schemas.android.com/apk/res/android}"
TOOLS = "{http://schemas.android.com/tools}"
NETWORK_PERMISSIONS = {
    "android.permission.INTERNET",
    "android.permission.ACCESS_NETWORK_STATE",
}


class PrivacyTest(unittest.TestCase):
    def test_dependency_network_permissions_are_removed(self):
        manifest = ET.parse(ROOT / "app/src/main/AndroidManifest.xml").getroot()
        permissions = {
            element.get(ANDROID + "name"): element
            for element in manifest.findall("uses-permission")
        }
        for permission in NETWORK_PERMISSIONS:
            with self.subTest(permission=permission):
                self.assertIn(permission, permissions)
                self.assertEqual(permissions[permission].get(TOOLS + "node"), "remove")
        self.assertEqual(manifest.find("application").get(ANDROID + "usesCleartextTraffic"), "false")

    def test_branding_preserves_installed_app_identity(self):
        manifest = ET.parse(ROOT / "app/src/main/AndroidManifest.xml").getroot()
        self.assertEqual(manifest.find("application").get(ANDROID + "label"), "Runtime")
        build = (ROOT / "app/build.gradle.kts").read_text()
        self.assertIn('applicationId = "com.fadileledath.runtimeinsights"', build)

    def test_no_network_clients_or_telemetry_sdks(self):
        forbidden_imports = re.compile(
            r"^\s*import\s+(?:java\.net\.|javax\.net\.|okhttp3\.|retrofit2\.|"
            r"io\.ktor\.client\.|com\.google\.firebase\.|io\.sentry\.|"
            r"com\.amplitude\.|com\.segment\.|com\.mixpanel\.)", re.MULTILINE
        )
        for source in (ROOT / "app/src/main").rglob("*.kt"):
            with self.subTest(source=str(source.relative_to(ROOT))):
                self.assertIsNone(forbidden_imports.search(source.read_text()))
        dependencies = (ROOT / "app/build.gradle.kts").read_text()
        self.assertNotRegex(dependencies.lower(), r"firebase|crashlytics|sentry|amplitude|mixpanel|segment|okhttp|retrofit|ktor-client")

    @unittest.skipUnless(os.environ.get("RUNTIME_MERGED_MANIFEST"), "No merged manifest supplied")
    def test_merged_manifest_does_not_grant_network_access(self):
        manifest = ET.parse(os.environ["RUNTIME_MERGED_MANIFEST"]).getroot()
        granted = {
            element.get(ANDROID + "name")
            for element in manifest
            if element.tag.startswith("uses-permission")
            and element.get(TOOLS + "node") != "remove"
        }
        self.assertFalse(granted & NETWORK_PERMISSIONS)


if __name__ == "__main__":
    unittest.main()
