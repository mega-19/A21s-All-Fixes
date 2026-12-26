"""Make Samsung's TelephonyManagerWrapper.checkCallControl allow the dialed
number unchanged. On this GSI, AOSP TelephonyManager.checkCallControl
returns "NotAllowed" for every number (even real MSISDNs), and Samsung's
ImsReadyToCall treats that as a fatal SipError 1001 before sending INVITE.
Stock OneUI returns the (possibly STK-modified) number. Returning the input
restores the 'allowed, unchanged' stock behaviour for IMS outgoing calls;
CS calls keep their own AOSP STK handling.
Applied to both the decode tree and the apktool build tree. Idempotent."""
import sys

TARGETS = [
    r"D:\A21s_VoLTE_Project\a21s_port\decode\imsservice\smali\com\sec\internal\helper\os\TelephonyManagerWrapper.smali",
    r"D:\A21s_VoLTE_Project\a21s_port\build\imsservice_test\smali\com\sec\internal\helper\os\TelephonyManagerWrapper.smali",
]

INVOKE = "invoke-virtual {v2, p1}, Landroid/telephony/TelephonyManager;->checkCallControl(Ljava/lang/String;)Ljava/lang/String;"


def patch(path: str) -> int:
    lines = open(path, encoding="utf-8", errors="replace").read().splitlines()
    changed = 0
    # locate checkCallControl method, then within it the invoke/move line
    in_method = False
    for i, line in enumerate(lines):
        if line.startswith(".method") and "checkCallControl(Ljava/lang/String;I)" in line:
            in_method = True
            continue
        if in_method and line.startswith(".end method"):
            break
        if not in_method:
            continue
        if INVOKE in line:
            lines[i] = line.replace(INVOKE, "move-object v2, p1")
            changed += 1
            # next non-empty line should be move-result-object v2 -> nop
            j = i + 1
            while j < len(lines) and lines[j].strip() == "":
                j += 1
            if j < len(lines) and "move-result-object v2" in lines[j]:
                indent = lines[j][: len(lines[j]) - len(lines[j].lstrip())]
                lines[j] = indent + "nop"
            break
        if "move-object v2, p1" in line:
            # already patched first step; fix trailing move-result if present
            j = i + 1
            while j < len(lines) and lines[j].strip() == "":
                j += 1
            if j < len(lines) and "move-result-object v2" in lines[j]:
                indent = lines[j][: len(lines[j]) - len(lines[j].lstrip())]
                lines[j] = indent + "nop"
                changed += 1
            break
    open(path, "w", encoding="utf-8", newline="\n").write("\n".join(lines) + "\n")
    print(f"{'patched' if changed else 'NOCHANGE'} {path} ({changed})")
    return 1 if changed else 0


def main():
    total = sum(patch(t) for t in TARGETS)
    print(f"total patched: {total} (expected {len(TARGETS)})")
    return 0 if total == len(TARGETS) else 1


if __name__ == "__main__":
    sys.exit(main())
