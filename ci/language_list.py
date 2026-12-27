#!/usr/bin/env python3
"""Make or check languages.list, the signed list of the languages Broady downloads.

The first line is the signature (ECDSA P-256 with SHA-256, DER, in hex) of all the bytes after it. Then come the number
of the list, the commit of main that has the files, and a line for each language: its tag, its own name (language_name)
and the SHA-256 of its file, with a tab between. core/LanguageList.java reads it, and refuses anything else.

make    Write the list of the files languages/*.properties on origin/main, with the next number, and sign it with the
        key in <key file>, which lies outside any repository. openssl reads the key and asks for its passphrase; this
        script never does. Nothing is written unless the signature is good for the public key in the app. The file of a
        language the app brings along (res/raw/carried_<language>.properties) becomes the one the list names.
check   Fail unless the list is signed for the public key in the app, names exactly the files at its commit, that commit
        is on main, and its number is higher than the one on main when it is another list. Fail too when a language the
        app brings along is another file than the one the list names, as the app would refuse it. <main> is main without
        the change that is checked, origin/main when it is not named.

Use: python3 ci/language_list.py make <key file>
     python3 ci/language_list.py check [<main>]
"""
import base64
import hashlib
import pathlib
import re
import subprocess
import sys
import tempfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
NAME = "languages.list"
LIST = ROOT / NAME
MAIN = "origin/main"
CARRIED = "carried_"
# As in core/LanguageList.java.
MAX_BYTES = 32 * 1024
LIST_RE = re.compile(rb"([0-9a-f]+)\n(([1-9][0-9]{0,8})\n([0-9a-f]{40})\n.*)", re.DOTALL)
TAG_RE = re.compile(r"[a-z]{2,3}(-[A-Za-z0-9]{2,8})*")
NAME_RE = re.compile(r"[^\x00-\x1f\x7f]{1,64}")


def run(*command, **more):
    return subprocess.run(command, cwd=ROOT, stdout=subprocess.PIPE, **more)


def git(*command):
    done = run("git", *command)
    if done.returncode:
        sys.exit("FAIL: git %s" % " ".join(command))
    return done.stdout


def content(number, commit):
    """All of the list but its signature."""
    lines = [str(number), commit]
    for path in git("ls-tree", "--name-only", commit, "languages/").decode().split():
        file = git("show", "%s:%s" % (commit, path))
        tag = path.removeprefix("languages/").removesuffix(".properties")
        name = re.search(r"^language_name=(.*)$", file.decode(), re.MULTILINE)
        if not TAG_RE.fullmatch(tag) or not name or not NAME_RE.fullmatch(name[1]):
            sys.exit("FAIL: %s at %s has a tag or a language_name the app would refuse" % (path, commit))
        lines.append("%s\t%s\t%s" % (tag, name[1], hashlib.sha256(file).hexdigest()))
    return ("\n".join(lines) + "\n").encode()


def carried():
    """The files of the languages the app brings along, each with its place in the repository at a commit."""
    for path in sorted((ROOT / "res/raw").glob(CARRIED + "*.properties")):
        yield path, "languages/" + path.name.removeprefix(CARRIED)


def read(data):
    """The signature, what is signed, the number and the commit of a list."""
    m = LIST_RE.fullmatch(data)
    if not m:
        sys.exit("FAIL: %s is not a signature, a number, a commit and languages" % NAME)
    return bytes.fromhex(m[1].decode()), m[2], int(m[3]), m[4].decode()


def listed(main):
    """The list at this commit of main, or None when it has none."""
    return git("show", "%s:%s" % (main, NAME)) if git("ls-tree", main, NAME) else None


def signed(signature, signs):
    """Whether this is the signature of these bytes for the public key in the app."""
    source = (ROOT / "src/io/github/eatheun/broady/core/LanguageDownloads.java").read_text(encoding="utf-8")
    key = bytes.fromhex(re.search(r'String KEY = "([0-9a-f]*)"', source)[1])
    with tempfile.TemporaryDirectory() as folder:
        public, sign = pathlib.Path(folder, "public"), pathlib.Path(folder, "signature")
        public.write_text("-----BEGIN PUBLIC KEY-----\n%s-----END PUBLIC KEY-----\n" % base64.encodebytes(key).decode())
        sign.write_bytes(signature)
        return not run("openssl", "dgst", "-sha256", "-verify", public, "-signature", sign, input=signs).returncode


def make(key):
    key = pathlib.Path(key).resolve()
    if not key.is_file():
        sys.exit("FAIL: there is no key file there")
    if any((folder / ".git").exists() for folder in key.parents):
        sys.exit("FAIL: the key is inside a repository. Move it out, and make a new one if it was ever committed")
    commit = git("rev-parse", "--verify", MAIN).decode().strip()
    before = [read(data) for data in (listed(MAIN), LIST.read_bytes() if LIST.exists() else None) if data]
    number = max([0] + [number for _, _, number, _ in before]) + 1
    text = content(number, commit)
    done = run("openssl", "dgst", "-sha256", "-sign", key, input=text)
    if done.returncode:
        sys.exit("FAIL: openssl did not sign; see above")
    if not signed(done.stdout, text):
        sys.exit("FAIL: this key does not belong to the public key in the app. Nothing is written")
    data = done.stdout.hex().encode() + b"\n" + text
    if len(data) > MAX_BYTES:
        sys.exit("FAIL: the list is larger than the %d bytes the app reads" % MAX_BYTES)
    LIST.write_bytes(data)
    for path, listed_as in carried():
        path.write_bytes(git("show", "%s:%s" % (commit, listed_as)))
    print("OK: %s number %d has %d languages, at %s" % (NAME, number, text.count(b"\n") - 2, commit))


def check(main=MAIN):
    if not LIST.is_file():
        sys.exit("FAIL: there is no " + NAME)
    data = LIST.read_bytes()
    signature, signs, number, commit = read(data)
    if len(data) > MAX_BYTES:
        sys.exit("FAIL: %s is larger than the %d bytes the app reads" % (NAME, MAX_BYTES))
    if not signed(signature, signs):
        sys.exit("FAIL: the signature of %s is not good for the public key in the app" % NAME)
    if run("git", "merge-base", "--is-ancestor", commit, main).returncode:
        sys.exit("FAIL: %s is not a commit of %s" % (commit, main))
    if content(number, commit) != signs:
        sys.exit("FAIL: %s does not name exactly the files at %s" % (NAME, commit))
    for path, listed_as in carried():
        if path.read_bytes() != git("show", "%s:%s" % (commit, listed_as)):
            sys.exit("FAIL: %s is not the file at %s, so the app would refuse it" % (path.relative_to(ROOT), commit))
    before = listed(main)
    if before and before != data and number <= read(before)[2]:
        sys.exit("FAIL: %s is another list than the one on main, so its number must be over %d" % (NAME, read(before)[2]))
    print("OK: %s number %d is signed for the app and names the files at %s" % (NAME, number, commit))


COMMANDS = {("make", 1): make, ("check", 0): check, ("check", 1): check}
command = COMMANDS.get((sys.argv[1] if len(sys.argv) > 1 else "", len(sys.argv) - 2))
if not command:
    sys.exit(__doc__[__doc__.index("Use:"):])
command(*sys.argv[2:])
