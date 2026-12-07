import os
import re
import sys


WATCH_MAC = os.environ.get("WATCH_MAC", "").strip().lower()
WATCH_SUFFIX = WATCH_MAC[-5:] if len(WATCH_MAC) >= 5 else ""
MAC_RE = re.compile(r"\b(?:[0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}\b")
PARTIAL_MAC_RE = re.compile(r"\b(?:XX:){4}[0-9A-Fa-f]{2}:[0-9A-Fa-f]{2}\b", re.IGNORECASE)


def redact_macs(text: str) -> str:
    def _repl(m: re.Match[str]) -> str:
        val = m.group(0)
        if WATCH_MAC and val.lower() == WATCH_MAC:
            return "<WATCH_MAC_REDACTED>"
        return "<MAC_REDACTED>"

    def _repl_partial(m: re.Match[str]) -> str:
        val = m.group(0)
        if WATCH_SUFFIX and val.lower().endswith(WATCH_SUFFIX):
            return "<WATCH_MAC_MASKED>"
        return "<MAC_MASKED>"

    text = MAC_RE.sub(_repl, text)
    text = PARTIAL_MAC_RE.sub(_repl_partial, text)
    return text


def main() -> None:
    lines = sys.stdin.read().splitlines()
    print(f"TOTAL_BT_DUMPSYS_LINES: {len(lines)}")

    section = ""
    context_remaining = 0
    in_bonded = False
    target_kw = re.compile(
        r"<WATCH_MAC_REDACTED>|<WATCH_MAC_MASKED>|Redmi Watch|com\.xiaomi\.wearable|u0a303|10303",
        re.IGNORECASE,
    )
    adapter_kw = re.compile(
        r"^\s*(enabled:|state:|mEnable:|mState:|mQuietEnable:|address:|name:|AdapterService|Profile:|HeadsetService|A2dpService|GattService|GattDebugUtils|Socket|RFCOMM|L2CAP|Bonded devices|BluetoothManagerService)",
        re.IGNORECASE,
    )
    error_kw = re.compile(
        r"(?:disconnect|error|fail|status=|timeout|bond).*(?:<WATCH_MAC_REDACTED>|<WATCH_MAC_MASKED>|Redmi Watch|xiaomi\.wearable)",
        re.IGNORECASE,
    )

    for raw in lines:
        line = redact_macs(raw)

        if "Bonded devices:" in line:
            in_bonded = True
            print(line)
            continue
        if in_bonded:
            if line.strip() == "" or (not line.startswith("    ") and not line.startswith("\t")):
                in_bonded = False
            elif target_kw.search(line):
                print(line)
                continue
            else:
                continue

        if re.match(r"^\s*(name|address):\s*", line) and "<WATCH_MAC_" not in line:
            print(re.sub(r":\s*.*$", ": <LOCAL_ADAPTER_REDACTED>", line))
            continue

        if adapter_kw.match(line):
            section = line.strip()
            print(line)
            continue

        if target_kw.search(line) or error_kw.search(line):
            print(f"[{section[:50]}] {line}")
            context_remaining = 4
            continue

        if context_remaining > 0:
            if "<MAC_REDACTED>" not in line and "<MAC_MASKED>" not in line:
                print(f"  (ctx) {line}")
            context_remaining -= 1


if __name__ == "__main__":
    main()
