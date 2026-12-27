#!/usr/bin/env python3
"""Test ci/language_list.py in a small repository of its own, with keys made for this run and thrown away after it.

Use: python3 test/language_list_test.py
"""
import pathlib
import shutil
import subprocess
import tempfile
import unittest

ROOT = pathlib.Path(__file__).resolve().parent.parent
APP = "src/io/github/eatheun/broady/core/LanguageDownloads.java"


class LanguageListTest(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.folder = pathlib.Path(folder.name)
        self.repo = self.folder / "repo"
        self.list = self.repo / "languages.list"
        for path in ("ci", "languages", pathlib.Path(APP).parent):
            (self.repo / path).mkdir(parents=True)
        shutil.copy(ROOT / "ci/language_list.py", self.repo / "ci")
        self.key = self.new_key("key")
        public = self.run_in(self.folder, "openssl", "pkey", "-in", self.key, "-pubout", "-outform", "DER").stdout
        (self.repo / APP).write_text('    static final String KEY = "%s";\n' % public.hex())
        self.git("init", "-q", "-b", "main")
        self.language("de", "Deutsch")
        self.language("ta", "தமிழ்")
        self.main = self.merge()

    def run_in(self, folder, *command):
        return subprocess.run(command, cwd=folder, capture_output=True, check=True)

    def git(self, *command):
        return self.run_in(self.repo, "git", "-c", "user.name=test", "-c", "user.email=test",
                           "-c", "commit.gpgsign=false", "-c", "core.hooksPath=/dev/null", *command).stdout.decode().strip()

    def new_key(self, name):
        key = self.folder / name
        self.run_in(self.folder, "openssl", "genpkey", "-algorithm", "EC", "-pkeyopt", "ec_paramgen_curve:P-256", "-out", key)
        return key

    def language(self, tag, name, more=""):
        (self.repo / "languages" / (tag + ".properties")).write_text("language_name=%s\n%s" % (name, more), encoding="utf-8")

    def merge(self):
        """Everything as it is now is the newest commit of main."""
        self.git("add", "-A")
        self.git("commit", "-q", "-m", "test")
        self.git("update-ref", "refs/remotes/origin/main", "HEAD")
        return self.git("rev-parse", "HEAD")

    def tool(self, *arguments):
        """What the script says and whether it went well. Whatever it says, it never holds the key."""
        done = subprocess.run(["python3", "ci/language_list.py", *map(str, arguments)], cwd=self.repo, capture_output=True, text=True)
        for line in self.key.read_text().splitlines()[1:-1]:
            self.assertNotIn(line, done.stdout + done.stderr)
        return done.returncode == 0, done.stdout + done.stderr

    def good(self, *arguments):
        well, said = self.tool(*arguments)
        self.assertTrue(well, said)

    def refused(self, why, *arguments):
        well, said = self.tool(*arguments)
        self.assertFalse(well, said)
        self.assertIn(why, said)

    def lines(self):
        return self.list.read_text(encoding="utf-8").split("\n")

    def test_a_list_is_made_and_found_good(self):
        self.good("make", self.key)
        self.assertEqual(["1", self.main], self.lines()[1:3])
        self.assertEqual(["de\tDeutsch", "ta\tதமிழ்", ""], [line.rpartition("\t")[0] for line in self.lines()[3:]])
        self.good("check")

    def test_the_number_goes_up(self):
        self.good("make", self.key)
        self.merge()
        self.language("ru", "Русский")
        newest = self.merge()
        self.good("make", self.key)
        self.assertEqual(["2", newest], self.lines()[1:3])
        self.assertIn("ru\tРусский", "\n".join(self.lines()))
        self.good("check")

    def test_the_key_must_lie_outside_a_repository(self):
        shutil.copy(self.key, self.repo / "key")
        (self.folder / "link").symlink_to(self.repo / "key")
        self.refused("inside a repository", "make", "key")
        self.refused("inside a repository", "make", self.folder / "link")
        self.refused("no key file", "make", self.folder / "nothing")
        self.assertFalse(self.list.exists())

    def test_another_key_writes_nothing(self):
        self.refused("does not belong to the public key", "make", self.new_key("other"))
        self.assertFalse(self.list.exists())

    def test_a_list_for_a_commit_that_was_not_merged_is_found(self):
        self.good("make", self.key)
        text = self.list.read_bytes().partition(b"\n")[2]
        self.git("commit", "-q", "--allow-empty", "-m", "not merged")
        self.sign(text.replace(self.main.encode(), self.git("rev-parse", "HEAD").encode()))
        self.refused("is not a commit of origin/main", "check")
        self.git("update-ref", "refs/remotes/origin/main", "HEAD")
        self.good("check")

    def test_a_language_the_app_would_refuse_is_not_listed(self):
        self.language("german", "Deutsch")
        self.merge()
        self.refused("the app would refuse", "make", self.key)

    def test_a_changed_list_is_found(self):
        self.refused("there is no languages.list", "check")
        self.good("make", self.key)
        good = self.list.read_bytes()
        for bad in (good.replace(b"Deutsch", b"Deutsc"), good.replace(b"\n1\n", b"\n2\n"), good + b"\n"):
            self.list.write_bytes(bad)
            self.refused("the signature of languages.list is not good", "check")
        self.list.write_bytes(good.partition(b"\n")[2])
        self.refused("is not a signature", "check")

    def test_a_list_for_other_files_is_found(self):
        self.good("make", self.key)
        text = self.list.read_bytes().partition(b"\n")[2]
        self.sign(text.replace(text[-9:-1], b"00000000"))
        self.refused("does not name exactly the files", "check")
        self.sign(text[:text.index(b"ta\t")])
        self.refused("does not name exactly the files", "check")
        self.sign(text.replace(self.main.encode(), b"0" * 40))
        self.refused("is not a commit of origin/main", "check")

    def test_another_list_needs_a_higher_number_than_main(self):
        self.good("make", self.key)
        self.merge()
        self.good("check")
        self.language("ru", "Русский")
        self.merge()
        self.good("make", self.key)
        text = self.list.read_bytes().partition(b"\n")[2]
        self.good("check")
        self.sign(b"1" + text[1:])
        self.refused("its number must be over 1", "check")

    def test_a_language_the_app_brings_along_is_the_listed_one(self):
        carried = self.repo / "res/raw/carried_de.properties"
        carried.parent.mkdir(parents=True)
        carried.write_text("language_name=Deutsch\nold=alt\n")
        self.good("make", self.key)
        self.assertEqual("language_name=Deutsch\n", carried.read_text())
        self.good("check")
        carried.write_text("language_name=Deutsch\nnew=neu\n")
        self.refused("res/raw/carried_de.properties is not the file at", "check")

    def sign(self, text):
        """What the owner of the key could sign by mistake."""
        done = subprocess.run(["openssl", "dgst", "-sha256", "-sign", self.key], input=text, capture_output=True, check=True)
        self.list.write_bytes(done.stdout.hex().encode() + b"\n" + text)


if __name__ == "__main__":
    unittest.main()
