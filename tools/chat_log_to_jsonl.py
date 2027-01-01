#!/usr/bin/env python3
"""Convert a chat-log session (Markdown) to JSON Lines.

    python3 tools/chat_log_to_jsonl.py chat-log/sessions/2026-11-24-chronos-build.md

One object per line: {"ts": ..., "role": ..., "text": ...}. Tool lines and meta
notes become {"role": "tool", "name": ..., "summary": ...} and {"role": "meta", ...}.
"""
import json
import pathlib
import re
import sys

TURN = re.compile(r"^## (User|Assistant) · (.+)$")
TOOL = re.compile(r"^`tool` (\S+) · (\S+) — (.*)$")
META = re.compile(r"^> meta · (.+)$")


def main() -> int:
    if len(sys.argv) != 2:
        print(__doc__)
        return 2
    path = pathlib.Path(sys.argv[1])
    if not path.is_file():
        print(f"no such file: {path}")
        return 1

    entries, current = [], None
    for line in path.read_text(encoding="utf-8").splitlines():
        turn = TURN.match(line)
        if turn:
            if current:
                entries.append(current)
            current = {"role": turn.group(1).lower(), "ts": turn.group(2).strip(), "text": ""}
            continue
        if line.startswith("# ") and current is None:
            continue
        tool = TOOL.match(line)
        if tool and current is None:
            entries.append({"role": "tool", "ts": tool.group(1), "name": tool.group(2), "summary": tool.group(3)})
            continue
        meta = META.match(line)
        if meta and current is None:
            entries.append({"role": "meta", "ts": meta.group(1), "text": ""})
            continue
        if current is not None:
            current["text"] += line + "\n"

    if current:
        entries.append(current)

    for entry in entries:
        if "text" in entry:
            entry["text"] = entry["text"].strip()
        print(json.dumps(entry, ensure_ascii=False))
    return 0


if __name__ == "__main__":
    sys.exit(main())
