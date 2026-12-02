"""Tests for the release version scripts (#170): python3 -m unittest discover -s scripts"""
import pathlib
import subprocess
import unittest

HERE = pathlib.Path(__file__).resolve().parent


def run(script, *args):
    return subprocess.run([str(HERE / script), *args], capture_output=True, text=True)


class VersionFromTagTest(unittest.TestCase):
    def test_a_release_tag_gives_its_version(self):
        for tag, version in [("v1.2.3", "1.2.3"), ("v0.0.1", "0.0.1"), ("v2099.999.999", "2099.999.999")]:
            result = run("version-from-tag.sh", tag)
            self.assertEqual(0, result.returncode, tag)
            self.assertEqual(version, result.stdout.strip())

    def test_leading_zeros_and_other_shapes_are_refused(self):
        for tag in ["v1.02.3", "v01.2.3", "v1.2.03", "1.2.3", "v1.2", "v1.2.3-rc1", "v2100.0.0", "v1.1000.0"]:
            self.assertNotEqual(0, run("version-from-tag.sh", tag).returncode, tag)


class VersionIncreasesTest(unittest.TestCase):
    def test_a_higher_version_passes(self):
        for new, latest in [("v1.2.4", "v1.2.3"), ("v1.3.0", "v1.2.9"), ("v2.0.0", "v1.999.999")]:
            self.assertEqual(0, run("version-increases.sh", new, latest).returncode, (new, latest))

    def test_the_first_release_passes(self):
        self.assertEqual(0, run("version-increases.sh", "v1.0.0").returncode)
        self.assertEqual(0, run("version-increases.sh", "v1.0.0", "").returncode)

    def test_a_lower_or_equal_version_is_refused(self):
        for new, latest in [("v1.1.1", "v1.2.0"), ("v1.2.0", "v1.2.0"), ("v0.9.9", "v1.0.0")]:
            result = run("version-increases.sh", new, latest)
            self.assertNotEqual(0, result.returncode, (new, latest))
            self.assertIn("isn't higher", result.stderr)

    def test_a_bad_tag_is_refused(self):
        self.assertNotEqual(0, run("version-increases.sh", "v1.02.0", "v1.1.0").returncode)
        self.assertNotEqual(0, run("version-increases.sh", "v1.2.0", "latest").returncode)


if __name__ == "__main__":
    unittest.main()
