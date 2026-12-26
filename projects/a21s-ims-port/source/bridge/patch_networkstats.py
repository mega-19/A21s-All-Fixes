"""Neutralize Samsung-only INetworkManagementService calls in
NetworkStatsOnPortHandler (start/stop/getNetworkStatsVideoCall do not exist
on AOSP INetworkManagementService -> NoSuchMethodError kills the whole
com.sec.imsservice process in ImsEndingCall.enter on every call end).
Video-call data-usage accounting only; voice calls unaffected.
Applied to both the decode tree and the apktool build tree."""
import sys

TARGETS = [
    r"D:\A21s_VoLTE_Project\a21s_port\decode\imsservice\smali\com\sec\internal\ims\servicemodules\volte2\NetworkStatsOnPortHandler.smali",
    r"D:\A21s_VoLTE_Project\a21s_port\build\imsservice_test\smali\com\sec\internal\ims\servicemodules\volte2\NetworkStatsOnPortHandler.smali",
]

REPLACEMENTS = {
    "startNetworkStatsOnPorts(Ljava/lang/String;II)V": [
        "    .locals 1",
        "",
        "    return-void",
    ],
    "stopNetworkStatsOnPorts(Ljava/lang/String;II)V": [
        "    .locals 1",
        "",
        "    return-void",
    ],
    "getNetworkStatsVideoCall()J": [
        "    .locals 2",
        "",
        "    const-wide/16 v0, 0x0",
        "",
        "    return-wide v0",
    ],
}


def patch(path: str) -> int:
    lines = open(path, encoding="utf-8", errors="replace").read().splitlines()
    out = []
    i = 0
    patched = 0
    while i < len(lines):
        line = lines[i]
        hit = None
        if line.startswith(".method"):
            for sig, body in REPLACEMENTS.items():
                if sig in line:
                    hit = (sig, body)
                    break
        if hit:
            sig, body = hit
            # skip .param/.line/.locals etc until .end method of this method
            out.append(line)
            out.extend(body)
            i += 1
            while i < len(lines) and not lines[i].startswith(".end method"):
                i += 1
            if i < len(lines):
                out.append(lines[i])
                i += 1
            patched += 1
            print(f"patched {sig} in {path}")
        else:
            out.append(line)
            i += 1
    # preserve LF endings (CRLF breaks sh/apktool smali on some setups)
    open(path, "w", encoding="utf-8", newline="\n").write("\n".join(out) + "\n")
    return patched


def main():
    total = 0
    for t in TARGETS:
        total += patch(t)
    print(f"total patched: {total} (expected {3 * len(TARGETS)})")
    return 0 if total == 3 * len(TARGETS) else 1


if __name__ == "__main__":
    sys.exit(main())
