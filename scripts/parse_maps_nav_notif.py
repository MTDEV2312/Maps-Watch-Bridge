import re
import sys


REDACT_KEYS = (
    "android.title=",
    "android.text=",
    "android.subText=",
    "android.bigText=",
    "android.infoText=",
    "android.summaryText=",
    "tickerText=",
)


def sanitize_line(line: str) -> str:
    for key in REDACT_KEYS:
        if key in line:
            prefix, val = line.split("=", 1)
            val_stripped = val.strip()
            if "String [length=" in val_stripped or val_stripped in ("null", ""):
                return line
            return f"{prefix}=<REDACTED len={len(val_stripped)}>"
    return line


def main() -> None:
    lines = sys.stdin.read().splitlines()
    in_maps_rec = False
    maps_recs = 0
    in_maps_agg = False
    in_wearable_rec = False
    wearable_summary = []

    for line in lines:
        # NotificationRecord blocks in Notification List
        if "NotificationRecord(" in line:
            in_maps_rec = "pkg=com.google.android.apps.maps" in line
            in_wearable_rec = "pkg=com.xiaomi.wearable" in line
            if in_maps_rec:
                maps_recs += 1
                print(f"\n=== MAPS NOTIFICATION RECORD #{maps_recs} ===")
                print(line)
            elif in_wearable_rec:
                wearable_summary.append(line.strip())
            continue

        if in_maps_rec:
            # Stop when leaving NotificationRecord block
            if line.strip() == "" or re.match(r"^\s{0,2}\S", line):
                in_maps_rec = False
            else:
                print(sanitize_line(line))
                continue

        if in_wearable_rec:
            if "flags=" in line and "originalFlags=" not in line:
                wearable_summary.append("  " + line.strip())
                in_wearable_rec = False
            elif line.strip() == "":
                in_wearable_rec = False

        # AggregatedStats block for com.google.android.apps.maps
        if "AggregatedStats{" in line:
            in_maps_agg = False
        if "key='com.google.android.apps.maps'" in line:
            in_maps_agg = True
            print("\n=== MAPS AGGREGATED STATS ===")
            print(line)
            continue
        if in_maps_agg:
            print(line)
            if line.strip().startswith("}") or "key='" in line:
                in_maps_agg = False

    if maps_recs == 0:
        print("MAPS_ACTIVE_RECORDS: 0")
    print("\n=== MI FITNESS ACTIVE SUMMARY ===")
    if wearable_summary:
        for s in wearable_summary:
            print(s)
    else:
        print("MI_FITNESS_ACTIVE_RECORDS: 0")


if __name__ == "__main__":
    main()
