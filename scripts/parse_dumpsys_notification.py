import re
import sys


def main() -> None:
    lines = sys.stdin.read().splitlines()
    print(f"TOTAL_LINES: {len(lines)}")
    headers = [l for l in lines if l and not l.startswith(" ") and not l.startswith("\t")]
    print("TOP_HEADERS:", headers[:50])

    section = ""
    in_target_pref = False
    in_target_rec = False

    for line in lines:
        if re.match(
            r"^\s{0,4}(Current Notification Manager state:|Notification List|Notification Listeners|Snoozed notifications|RankingHelper|Notification Preferences|AppSettings|ManagedServices|Zen Mode|Condition Providers|Notification Assistant|AggregatedStats|Promoted)",
            line,
        ):
            section = line.strip()
            in_target_pref = False
            in_target_rec = False
            print(f"\n--- SECTION: {section} ---")
            continue

        if any(
            k in section
            for k in ["Notification Listeners", "ManagedServices", "Notification Assistant", "Current Notification"]
        ):
            if any(
                k in line
                for k in [
                    "xiaomi",
                    "wearable",
                    "Enabled:",
                    "Live:",
                    "ComponentInfo",
                    "Snoozed",
                    "approved",
                    "Requested",
                    "NotificationListener",
                    "mServices",
                    "ConnectionRecord",
                    "mUser",
                    "Live listeners",
                    "Approved",
                    "Disallowed",
                    "Requested packages",
                ]
            ):
                print(line)
        elif "Notification List" in section:
            if "NotificationRecord(" in line:
                in_target_rec = "com.google.android.apps.maps" in line or "com.xiaomi.wearable" in line
            if in_target_rec:
                if any(
                    k in line
                    for k in [
                        "android.text=",
                        "android.subText=",
                        "android.bigText=",
                        "android.title=",
                        "android.infoText=",
                        "tickerText=",
                    ]
                ):
                    print(line.split("=")[0] + "=<REDACTED_IF_ACTIVE>")
                else:
                    print(line)
        elif any(k in section for k in ["RankingHelper", "Notification Preferences", "AppSettings"]):
            if ("AppSettings:" in line or "pkg=" in line) and line.startswith("    "):
                in_target_pref = "com.google.android.apps.maps" in line or "com.xiaomi.wearable" in line
            if in_target_pref:
                print(line)


if __name__ == "__main__":
    main()
