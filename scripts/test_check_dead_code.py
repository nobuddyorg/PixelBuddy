"""Tests for check-dead-code.py: python3 -m unittest discover -s scripts"""
import importlib.util
import pathlib
import tempfile
import unittest

HERE = pathlib.Path(__file__).resolve().parent
spec = importlib.util.spec_from_file_location("check_dead_code", HERE / "check-dead-code.py")
check = importlib.util.module_from_spec(spec)
spec.loader.exec_module(check)


class DeadCodeTest(unittest.TestCase):
    def found(self, files: dict[str, str]) -> list[str]:
        with tempfile.TemporaryDirectory() as folder:
            root = pathlib.Path(folder)
            for name, text in files.items():
                path = root / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text(text, encoding="utf-8")
            return check.dead_code(root)

    def test_an_unused_declaration_is_found_with_its_line(self):
        found = self.found({"core/src/main/kotlin/A.kt": "/* a\n b */\nval lonely: Int get() = 1\n"})
        self.assertEqual(["core/src/main/kotlin/A.kt:3: nothing uses val lonely"], found)

    def test_every_kind_is_found(self):
        code = (
            "internal fun <T> List<T>.first2(): T = TODO()\n"
            "private class Sizes2(\n    val spread: Int,\n)\n"
            "object Alone\ninterface Bare\nfun Map<String, Int>.reach() = 1\n"
        )
        names = [line.rsplit(" ", 1)[1] for line in self.found({"app/src/main/kotlin/A.kt": code})]
        self.assertEqual(["first2", "Sizes2", "spread", "Alone", "Bare", "reach"], names)

    def test_a_comment_is_no_use(self):
        code = "fun lonely() = 1 // lonely\n/** [lonely] */\n"
        self.assertEqual(1, len(self.found({"app/src/main/kotlin/A.kt": code})))

    def test_a_use_in_code_xml_or_a_test_counts(self):
        declared = {"app/src/main/kotlin/A.kt": "class Shown\n"}
        for other in ("app/src/main/kotlin/B.kt", "app/src/main/AndroidManifest.xml", "app/src/test/kotlin/T.kt"):
            with self.subTest(other):
                self.assertEqual([], self.found({**declared, other: "Shown"}))

    def test_what_overrides_or_has_a_receiver_only_isnt_reported(self):
        code = "override fun onCreate() = 1\nprivate val Shape.Side.Left get() = Left\n"
        self.assertEqual([], self.found({"app/src/main/kotlin/A.kt": code}))

    def test_tests_and_build_folders_arent_checked(self):
        for path in ("app/src/test/kotlin/A.kt", "core/testing/src/main/kotlin/A.kt", "app/build/x/src/main/A.kt"):
            with self.subTest(path):
                self.assertEqual([], self.found({path: "fun lonely() = 1\n"}))

    def test_the_repository_has_none(self):
        self.assertEqual([], check.dead_code(HERE.parent))


if __name__ == "__main__":
    unittest.main()
