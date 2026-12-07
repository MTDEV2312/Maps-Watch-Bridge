import collections
import re
import sys


MAC_RE = re.compile(r"\b(?:[0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}\b")
IP_RE = re.compile(r"\b\d{1,3}(?:\.\d{1,3}){3}\b")
LONG_NUM_RE = re.compile(r"\b\d{9,}\b")
TAG_RE = re.compile(r"^\d{2}-\d{2}\s+\d{2}:\d{2}:\d{2}\.\d{3}\s+([VDIWEFA])/([^\s(]+)\(\s*(\d+)\):\s*(.*)$")


def redact(text: str) -> str:
    text = MAC_RE.sub("<MAC_REDACTED>", text)
    text = IP_RE.sub("<IP_REDACTED>", text)
    text = LONG_NUM_RE.sub("<ID_REDACTED>", text)
    return text


def main() -> None:
    lines = sys.stdin.read().splitlines()
    tag_counts: collections.Counter[tuple[str, str]] = collections.Counter()
    err_lines: list[str] = []
    sync_lines: list[str] = []

    err_kw = re.compile(
        r"exception|error|fail|crash|nullpointer|reject|drop|skip|filter|ignore|block|ongoing|local_only|navigation|maps",
        re.IGNORECASE,
    )
    sync_kw = re.compile(
        r"notify|notif|sync|ble|watch|send|push|wear|proto|msg|message|queue|listener|gatt|spp",
        re.IGNORECASE,
    )

    for raw in lines:
        m = TAG_RE.match(raw)
        if not m:
            continue
        lvl, tag, pid, msg = m.groups()
        tag_counts[(lvl, tag)] += 1
        safe = redact(f"{raw[:22]} {lvl}/{tag}({pid}): {msg}")
        if lvl in ("E", "W", "F") or err_kw.search(tag) or err_kw.search(msg):
            err_lines.append(safe)
        if sync_kw.search(tag) or sync_kw.search(msg):
            sync_lines.append(safe)

    print(f"TOTAL_PARSED_LINES: {sum(tag_counts.values())}")
    print("=== TOP TAGS (level, tag, count) ===")
    for (lvl, tag), cnt in tag_counts.most_common(40):
        print(f"{cnt:5d}  {lvl}/{tag}")

    print("\n=== ERRORS / WARNINGS / FILTER KEYWORDS (last 80) ===")
    for l in err_lines[-80:]:
        print(l)

    print("\n=== NOTIFICATION / SYNC / BLE LINES (last 100) ===")
    for l in sync_lines[-100:]:
        print(l)


if __name__ == "__main__":
    main()
