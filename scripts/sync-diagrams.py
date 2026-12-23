#!/usr/bin/env python3
"""Keeps Mermaid blocks in the Markdown docs identical to docs/diagrams/*.mmd.

In any Markdown file, a block between

    <!-- diagram:NAME -->
    <!-- /diagram -->

is replaced by a ```mermaid fence containing docs/diagrams/NAME.mmd and a link to the
rendered NAME.svg. Run it after editing a diagram:  python3 scripts/sync-diagrams.py
Pass --check to fail (exit 1) when a document is out of date, e.g. in CI.
"""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
DIAGRAMS = ROOT / "docs" / "diagrams"
PATTERN = re.compile(r"<!-- diagram:([a-z0-9-]+) -->.*?<!-- /diagram -->", re.S)


def render(md_path: pathlib.Path, name: str) -> str:
    source = (DIAGRAMS / f"{name}.mmd").read_text().rstrip()
    svg = (DIAGRAMS / f"{name}.svg").relative_to(ROOT)
    rel = pathlib.Path(*([".."] * (len(md_path.relative_to(ROOT).parts) - 1))) / svg
    return (
        f"<!-- diagram:{name} -->\n```mermaid\n{source}\n```\n\n"
        f"<sub>Source: [`{name}.mmd`]({rel.with_suffix('.mmd').as_posix()}) · "
        f"rendered: [`{name}.svg`]({rel.as_posix()})</sub>\n<!-- /diagram -->"
    )


def main() -> int:
    check = "--check" in sys.argv
    stale = []
    for md in sorted(ROOT.glob("**/*.md")):
        if "node_modules" in md.parts:
            continue
        text = md.read_text()
        updated = PATTERN.sub(lambda m: render(md, m.group(1)), text)
        if updated != text:
            stale.append(md.relative_to(ROOT))
            if not check:
                md.write_text(updated)
    verb = "out of date" if check else "updated"
    for path in stale:
        print(f"{verb}: {path}")
    return 1 if check and stale else 0


if __name__ == "__main__":
    sys.exit(main())
