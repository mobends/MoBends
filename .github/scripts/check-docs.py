#!/usr/bin/env python3
"""Checks docs/: every relative link leads to a file, and every #anchor to a heading in it. The guide's
pages (docs/guide/) also need the front matter mobends.com lists them by, and link only to each other,
as the site has nothing else of the repository. Run from the repository root."""
import re
import sys
from pathlib import Path

GUIDE = Path("docs/guide")
SITE_SECTIONS = {"configuration", "kumo-tutorials", "kumo-reference"}
errors = []


def error(file, line, message):
    errors.append(message)
    print(f"::error file={file},line={line}::{message}")


def text_lines(file):
    """The numbered lines outside code blocks."""
    fence = None
    for number, line in enumerate(file.read_text(encoding="utf-8").splitlines(), 1):
        mark = re.match(r"\s*(```+|~~~+)", line)
        if mark and fence is None:
            fence = mark[1]
        elif mark and mark[1].startswith(fence):
            fence = None
        elif fence is None:
            yield number, line


def anchors(file):
    """GitHub's (and the site's) ids of the headings."""
    found, seen = set(), {}
    for _, line in text_lines(file):
        heading = re.match(r"#{1,6}\s+(.*?)\s*#*$", line)
        if not heading:
            continue
        text = re.sub(r"\[([^\]]*)\]\([^)]*\)", r"\1", heading[1])
        slug = re.sub(r"[^\w\- ]", "", text.lower()).replace(" ", "-")
        count = seen.get(slug, 0)
        seen[slug] = count + 1
        found.add(f"{slug}-{count}" if count else slug)
    return found


for file in sorted(Path("docs").rglob("*.md")):
    in_guide = GUIDE in file.parents
    if in_guide:
        front = re.match(r"---\n(.*?)\n---\n", file.read_text(encoding="utf-8"), re.S)
        fields = dict(re.findall(r"^(\w+): *(.*)$", front[1], re.M)) if front else {}
        if not fields.get("title") or fields.get("section") not in SITE_SECTIONS or not fields.get("order", "").isdigit():
            error(file, 1, f"A guide page's front matter needs a title, an order and a section ({', '.join(sorted(SITE_SECTIONS))}).")
    for number, line in text_lines(file):
        for target in re.findall(r"\]\(([^)\s]+)\)", re.sub(r"`[^`]*`(?!\])", "", line)):
            if re.match(r"[a-z]+:", target):
                continue
            path, _, anchor = target.partition("#")
            to = (file.parent / path).resolve() if path else file.resolve()
            if in_guide and GUIDE.resolve() not in to.parents:
                error(file, number, f"'{target}' leads out of docs/guide, which mobends.com doesn't have. Link to it on GitHub in full.")
            elif in_guide and path and to.suffix != ".md":
                error(file, number, f"'{target}' has to be a .md page.")
            elif not to.exists():
                error(file, number, f"'{target}' leads to nothing.")
            elif anchor and to.suffix == ".md" and anchor not in anchors(to):
                error(file, number, f"'{target}': there is no such heading.")

sys.exit(1 if errors else 0)
