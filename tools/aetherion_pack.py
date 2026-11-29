"""Builds the Aetherion download from the pack as its maker has it (2.x): the zip SkyGlass fetches when "Use Aetherion" is turned on.

Usage (nothing is fetched or uploaded here):
    python -I tools/aetherion_pack.py <AETHERION.zip> <out dir>

Writes <out dir>/Aetherion-<version>.zip and its .sha256, and prints the three lines for packs/Aetherion.java (VERSION, SIZE, SHA256)
and the command that puts the file on GitHub. The version is the pack's own ("catharsis:pack/v1" in pack.mcmeta).

The download is public, so only what a resource pack needs goes in: files of the kinds in KEEP; text files only in a "texts" folder.
Everything else is left out and listed (desktop.ini, notes someone forgot in a folder). Text that looks private - a path with a user
name, a mail address, a long number - stops the build: look at the file, then take it out of the pack.
"""
import hashlib
import json
import os
import re
import sys
import zipfile

KEEP = (".png", ".mcmeta", ".json", ".properties", ".ttf", ".otf", ".ogg", ".fsh", ".vsh", ".glsl")
TEXT = (".mcmeta", ".json", ".properties", ".txt", ".fsh", ".vsh", ".glsl")
PRIVATE = (
    ("a path with a user name", re.compile(r"([A-Za-z]:\\+Users\\|/Users/[A-Za-z]|/home/[a-z])")),
    ("a mail address", re.compile(r"[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+\.[a-z]{2,}")),
    ("a long number", re.compile(r"(?<![0-9.])[0-9]{10,}(?![0-9.])")),
)


def wanted(name):
    low = name.lower()
    if low.endswith(".txt"):
        return "/texts/" in low
    return low.endswith(KEEP)


def main(src, out_dir):
    with zipfile.ZipFile(src) as z:
        meta = json.loads(z.read("pack.mcmeta").decode("utf-8"))
        version = meta["catharsis:pack/v1"]["version"]
        if not re.fullmatch(r"\d+(\.\d+)*", version):
            sys.exit(f"the pack's version is not a plain number: {version!r}")
        keep, left_out, private = [], [], []
        for info in z.infolist():
            if info.is_dir():
                keep.append(info)  # the pack's folders stay as they are: a sub-pack may be looked up by its folder
                continue
            if not wanted(info.filename):
                left_out.append(info.filename)
                continue
            if info.filename.lower().endswith(TEXT):
                text = z.read(info).decode("utf-8", "replace")
                for what, rx in PRIVATE:
                    if rx.search(text):
                        private.append(f"{info.filename}: {what}")
            keep.append(info)
        if private:
            sys.exit("looks private, nothing written:\n  " + "\n  ".join(private))
        os.makedirs(out_dir, exist_ok=True)
        name = f"Aetherion-{version}.zip"
        target = os.path.join(out_dir, name)
        with zipfile.ZipFile(target, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as out:
            for info in keep:  # the same order, dates and kinds of entries as in the pack
                copy = zipfile.ZipInfo(info.filename, info.date_time)
                copy.external_attr = info.external_attr
                if info.is_dir():
                    out.writestr(copy, b"")
                    continue
                copy.compress_type = zipfile.ZIP_STORED if info.compress_type == zipfile.ZIP_STORED else zipfile.ZIP_DEFLATED
                out.writestr(copy, z.read(info))
    digest = hashlib.sha256()
    with open(target, "rb") as f:
        for block in iter(lambda: f.read(1 << 20), b""):
            digest.update(block)
    sha = digest.hexdigest()
    size = os.path.getsize(target)
    with open(target + ".sha256", "w", encoding="ascii", newline="\n") as f:
        f.write(f"{sha}  {name}\n")
    print(f"{name}: {sum(not i.is_dir() for i in keep)} files, {size} bytes")
    for n in left_out:
        print(f"  left out: {n}")
    print("\npacks/Aetherion.java:")
    print(f'\tpublic static final String VERSION = "{version}";')
    print(f"\tprivate static final long SIZE = {size}L;")
    print(f'\tprivate static final String SHA256 = "{sha}";')
    print("\nGitHub (a release of its own, never the latest - the updater and the website read the latest one):")
    print(f'\tgh release create aetherion-{version} "{name}" "{name}.sha256" --repo Noxtryn/SkyGlass --latest=false --title "Aetherion {version}" --notes-file <notes>')


if __name__ == "__main__":
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    main(sys.argv[1], sys.argv[2])
