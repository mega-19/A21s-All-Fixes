"""Patch vendor mixer_paths.xml for AP-side IMS audio on SM-A217F.

Two scoped changes (stock incall NB paths untouched, so GSM/NB CS calls keep
working):

1. communication-*-mic (handset/speaker/headset): route-apcall-mic ->
   route-ap-record, drop set-call-wdma4-16bit-config. (Same fix as
   amikhasenko/ims device_a21s_common.patch.)

2. incall_wb-* and incall_nb-* wrappers (handset/speaker/headset/headpone
   RX+TX): the stock wrappers delegate to incall_* leaves, which route RX
   from the modem VSS bridge and TX to the CP (route-cp-tx). AP IMS media
   (Phh, AMR-NB) is classified by the HAL as volte_cp_nb call streams, so
   IMS audio was silent both ways. Redefine the WB and NB wrappers with AP
   routing: RX via route-apcall-vpcmoutdais-to-rxse-to-bdsrccoms + media-*
   (same as communication-* RX), TX via route-ap-record.
   NOTE: this also reroutes CS voice through AP paths (CS becomes silent);
   IMS is the primary service on this device and CS on this line needs
   balance the user does not keep. Revisit if CS fallback becomes needed.
"""
import os
import sys

SRC = r"D:\A21s_VoLTE_Project\bridge\mixer_paths_stock.xml"
DST = r"D:\A21s_VoLTE_Project\a21s_port\module\a21s_ims_port\mixer_paths_patched.xml"

COMM_MIC = {"communication-handset-mic", "communication-speaker-mic", "communication-headset-mic"}

APCALL_RX = "route-apcall-vpcmoutdais-to-rxse-to-bdsrccoms"
VSS_RX = "route-vssrxif-vssbridge-rxse-to-bdsrccom4"
DAI4_B = "route-vpcmoutdai4-to-bdsrccom4_b"
WDMA_CFG = "set-call-wdma4-16bit-config"

# name -> list of inner <path>/<ctl> lines (without indentation)
WB_REPLACE = {
    # RX: keep BD_SRCCOM4_A=MCD_RXSE (handset speaker source mux) from the
    # stock VSS line, then override MCD_RXSE_A to the AP dai0 via the apcall
    # line. media-* afterwards resets com0-3 to direct dai*, com4 stays RXSE.
    "incall_wb-handset": [
        f'<path name="{VSS_RX}" />',
        f'<path name="{APCALL_RX}" />',
        '<path name="media-handset" />',
        f'<path name="{DAI4_B}" />',
        '<ctl name="ABOX Sound Type" value="VOICE" />',
    ],
    "incall_wb-speaker": [
        f'<path name="{VSS_RX}" />',
        f'<path name="{APCALL_RX}" />',
        '<path name="media-speaker" />',
        f'<path name="{DAI4_B}" />',
        '<ctl name="ABOX Sound Type" value="SPEAKER" />',
    ],
    "incall_wb-headset": [
        f'<path name="{VSS_RX}" />',
        f'<path name="{APCALL_RX}" />',
        '<path name="media-headset" />',
        f'<path name="{DAI4_B}" />',
        '<ctl name="ABOX Sound Type" value="HEADSET" />',
    ],
    "incall_wb-headphone": [
        f'<path name="{VSS_RX}" />',
        f'<path name="{APCALL_RX}" />',
        '<path name="media-headphone" />',
        f'<path name="{DAI4_B}" />',
        '<ctl name="ABOX Sound Type" value="HEADSET" />',
    ],
    # TX mic wrappers intentionally NOT redefined here: see TX_REPLACE below
    # which redefines the incall-*-mic leaves directly.
}

# Direct AP TX leaves: redefine incall-*-mic (the leaves volte_cp_nb/wb-*
# wrap) with the clean AP record tap (UAIF0 -> NSRC4 -> WDMA4 -> VPCMIN_DAI0/
# DAI2, same as media-mic/recognition), bypassing the VSS TXSE processing
# chain the stock route-cp-tx feeds. Stock TXSE/AEC gates the mic in bursts
# (RMS logs show voice only sporadically) when its echo reference from the
# modem RX bridge is empty; the direct WDMA4 tap without UAIF0 delivered
# digital silence (WDMA4 source must be NSRC4 fed from UAIF0).
# WDMA4 config is kept (48kHz/16bit/stereo) as in stock.
TX_REPLACE = {
    "incall-handset-mic": [
        '<path name="dev-dual-mic" />',
        f'<path name="{WDMA_CFG}" />',
        '<path name="route-ap-record" />',
        '<ctl name="ABOX Sound Type" value="VOICE" />',
    ],
    "incall-speaker-mic": [
        '<path name="dev-dual-invert-mic" />',
        f'<path name="{WDMA_CFG}" />',
        '<path name="route-ap-record" />',
        '<ctl name="ABOX Sound Type" value="SPEAKER" />',
    ],
    "incall-headset-mic": [
        '<path name="dev-headset-mic" />',
        f'<path name="{WDMA_CFG}" />',
        '<path name="route-ap-record" />',
        '<ctl name="ABOX Sound Type" value="HEADSET" />',
    ],
}

# Same AP routing for the NB wrappers (Phh negotiates AMR-NB, so the HAL
# selects volte_cp_nb call streams, not WB).
for _k in list(WB_REPLACE.keys()):
    WB_REPLACE[_k.replace("incall_wb-", "incall_nb-")] = WB_REPLACE[_k]


def find_block(lines, name):
    """Return (start, end_exclusive) of definition block for path name."""
    needle = f'<path name="{name}">'
    for i, l in enumerate(lines):
        if needle in l and not l.rstrip().endswith("/>"):
            depth = 1
            j = i + 1
            while j < len(lines) and depth > 0:
                if "<path " in lines[j] and "/>" not in lines[j]:
                    depth += 1
                elif "</path>" in lines[j]:
                    depth -= 1
                j += 1
            return i, j
    return None


def main():
    lines = open(SRC, encoding="utf-8", errors="replace").read().splitlines()
    lines = [l.rstrip("\r") for l in lines]

    # Pass 1: communication mic paths
    patched_comm = 0
    out = []
    i = 0
    while i < len(lines):
        line = lines[i]
        name = next((t for t in COMM_MIC if f'<path name="{t}">' in line), None)
        if name is None:
            out.append(line)
            i += 1
            continue
        out.append(line)
        i += 1
        depth = 1
        block_patched = False
        while i < len(lines) and depth > 0:
            l = lines[i]
            if f'<path name="{WDMA_CFG}" />' in l:
                i += 1
                block_patched = True
                continue
            if '<path name="route-apcall-mic" />' in l:
                l = l.replace("route-apcall-mic", "route-ap-record")
                block_patched = True
            out.append(l)
            if "<path " in l and "/>" not in l:
                depth += 1
            elif "</path>" in l:
                depth -= 1
            i += 1
        if block_patched:
            patched_comm += 1
            print(f"patched comm {name}")
    lines = out

    # Pass 2: incall_wb wrapper redefinitions (process from bottom up so
    # indices stay valid)
    spans = []
    for name, inner in {**WB_REPLACE, **TX_REPLACE}.items():
        r = find_block(lines, name)
        if r is None:
            print(f"MISSING {name}")
            continue
        spans.append((r[0], r[1], name, inner))
    for start, end, name, inner in sorted(spans, reverse=True):
        indent = lines[start][: len(lines[start]) - len(lines[start].lstrip())]
        new_block = [lines[start]] + [f"{indent}\t{x}" for x in inner] + [f"{indent}</path>"]
        lines[start:end] = new_block
        print(f"patched wb {name}")
    patched_wb = len(spans)

    os.makedirs(os.path.dirname(DST), exist_ok=True)
    open(DST, "w", encoding="utf-8", newline="\n").write("\n".join(lines) + "\n")
    print(f"wrote {DST}, comm={patched_comm}/{len(COMM_MIC)} wb={patched_wb}/{len(WB_REPLACE)} tx={patched_wb - len(WB_REPLACE)}/{len(TX_REPLACE)}")
    ok = patched_comm == len(COMM_MIC) and patched_wb == len(WB_REPLACE) + len(TX_REPLACE)
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
