"""Apply the GSI port patches to the apktool smali tree.

Idempotent: every replacement is checked, and already-patched files are
skipped. Run this after a fresh `apktool d`.
"""
import os
import re
import sys

ROOT = r'D:\a21s_port\build\imsservice_test\smali'

# Calls that must be tolerated on the GSI, mapped to the exception they throw.
MISSING_FRAMEWORK = {
    'Landroid/telephony/ServiceState;->getMobileDataRegState': 'Ljava/lang/NoSuchMethodError;',
    'Landroid/telephony/ServiceState;->getRilMobileDataRadioTechnology': 'Ljava/lang/NoSuchMethodError;',
    'Landroid/telephony/ServiceState;->getSnapshotStatus': 'Ljava/lang/NoSuchMethodError;',
    'Landroid/telephony/ServiceState;->isPsOnlyReg': 'Ljava/lang/NoSuchMethodError;',
    'Landroid/telephony/TelephonyManager;->checkCallControl': 'Ljava/lang/NoSuchMethodError;',
    'Landroid/telephony/TelephonyManager;->getBtid': 'Ljava/lang/NoSuchMethodError;',
    'Landroid/telephony/TelephonyManager;->getCellLocationBySubId': 'Ljava/lang/NoSuchMethodError;',
    'Landroid/telephony/TelephonyManager;->getKeyLifetime': 'Ljava/lang/NoSuchMethodError;',
    'Landroid/telephony/TelephonyManager;->getRand': 'Ljava/lang/NoSuchMethodError;',
    'Landroid/telephony/TelephonyManager;->getSubscriberIdForUiccAppType': 'Ljava/lang/NoSuchMethodError;',
    'Landroid/telephony/TelephonyManager;->hasCall': 'Ljava/lang/NoSuchMethodError;',
    'Landroid/telephony/TelephonyManager;->isGbaSupported': 'Ljava/lang/NoSuchMethodError;',
    'Landroid/telephony/TelephonyManager;->setGbaBootstrappingParams': 'Ljava/lang/NoSuchMethodError;',
    'Lcom/android/internal/telephony/uicc/IccUtils;->getIccType': 'Ljava/lang/NoSuchMethodError;',
    # The GSI only lets uid 0/1000 publish servicemanager entries. We reach the
    # Samsung stack through the exported Android Service instead, so a denied
    # registration must not abort initialisation.
    'Landroid/os/ServiceManager;->addService': 'Ljava/lang/SecurityException;',
    # Non-system UIDs cannot write system properties (SELinux property_service
    # denies it). These setters only push RIL/SMS tuning values; failing them
    # must not crash the (persistent) IMS process.
    'Landroid/os/SystemProperties;->set': 'Ljava/lang/RuntimeException;',
}

INVOKE_LINE = re.compile(
    r'^(\s*)invoke-(?:virtual|static|direct|super|interface)(?:/range)?\s+'
    r'\{[^}]*\},\s*(L[^;]+;->[A-Za-z0-9_$]+)(\([^)]*\)\S+)\s*$'
)
MOVE_RESULT = re.compile(r'^\s*move-result(?:-object|-wide)?\s+([vp]\w+)\s*$')
ALREADY_WRAPPED = re.compile(r'^\s*:try_start_fw\d+\s*$')
FIELD_GET = re.compile(
    r'^(\s*)sget(?:-object|-boolean|-byte|-char|-short|-wide)?\s+'
    r'([vp]\w+),\s*(L[^;]+;->[A-Za-z0-9_$]+):(\S+)\s*$'
)

# Samsung framework static fields that do not exist on the GSI. Reads are
# replaced by a type-correct literal (0/null/"") so feature checks fall back to
# the AOSP code path instead of throwing NoSuchFieldError.
MISSING_FIELDS = {
    'Landroid/os/Build$VERSION;->SEM_INT',   # OneUI version integer
}

# Samsung-renamed framework fields: keep the access but point at the AOSP
# equivalent instead of nulling it out.
FIELD_ALIASES = {
    'Landroid/os/UserHandle;->SEM_CURRENT': 'Landroid/os/UserHandle;->CURRENT',
}

PATCHES = [
    # --- Knox provider is not present on the GSI. Point the RCS-allowed
    # setting at Settings.System instead so observer registration succeeds.
    (
        r'com\sec\internal\constants\ims\ImsConstants$SystemSettings.smali',
        '''    const-string v1, "com.sec.knox.provider2"

    const-string v3, "PhoneRestrictionPolicy"

    const-string v5, "isRCSEnabled"
''',
        '''    const-string v1, "settings"

    const-string v3, "system"

    const-string v5, "isRCSEnabled"
''',
    ),
    # --- Samsung added TelephonyManager.getGroupIdLevel2(int); AOSP has only
    # getGroupIdLevel1. Treat GID2 as absent so profile matching falls back to
    # the regular MCC/MNC/IMSI rules.
    (
        r'com\sec\internal\helper\os\TelephonyManagerWrapper.smali',
        '''    invoke-virtual {v0, p1}, Landroid/telephony/TelephonyManager;->getGroupIdLevel2(I)Ljava/lang/String;

    move-result-object v0
''',
        '''    :try_start_gid2
    invoke-virtual {v0, p1}, Landroid/telephony/TelephonyManager;->getGroupIdLevel2(I)Ljava/lang/String;

    move-result-object v0
    :try_end_gid2
    .catch Ljava/lang/NoSuchMethodError; {:try_start_gid2 .. :try_end_gid2} :catch_gid2

    goto :after_gid2

    :catch_gid2
    const/4 v0, 0x0

    :after_gid2
''',
    ),
    # --- ImsServiceStub registers the soft/network reset receiver as
    # UserHandle.ALL, which needs INTERACT_ACROSS_USERS_FULL (signature-only on
    # the GSI). Register it for the current user instead: the app only runs as
    # user 0, so behaviour is unchanged without the privileged cross-user bit.
    (
        r'com\sec\internal\ims\imsservice\ImsServiceStub.smali',
        '''    new-instance v2, Lcom/sec/internal/ims/imsservice/ImsServiceStub$3;

    invoke-direct {v2, p0}, Lcom/sec/internal/ims/imsservice/ImsServiceStub$3;-><init>(Lcom/sec/internal/ims/imsservice/ImsServiceStub;)V

    sget-object v3, Landroid/os/UserHandle;->ALL:Landroid/os/UserHandle;
''',
        '''    new-instance v2, Lcom/sec/internal/ims/imsservice/ImsServiceStub$3;

    invoke-direct {v2, p0}, Lcom/sec/internal/ims/imsservice/ImsServiceStub$3;-><init>(Lcom/sec/internal/ims/imsservice/ImsServiceStub;)V

    sget-object v3, Landroid/os/UserHandle;->CURRENT_OR_SELF:Landroid/os/UserHandle;
''',
    ),
    # --- TAPI is the RCS client API server and needs rcsopenapi.jar, which the
    # GSI does not ship. Constructing it dereferences GSMA constants that cannot
    # be stubbed faithfully, and none of it is used by VoLTE/ImsService, so skip
    # its construction entirely (every later use of mTapiServiceManager is
    # null-checked).
    (
        r'com\sec\internal\ims\servicemodules\ServiceModuleManager.smali',
        '''    .line 395
    :cond_d
    iget-object v0, v1, Lcom/sec/internal/ims/servicemodules/ServiceModuleManager;->mTapiServiceManager:Lcom/sec/internal/ims/servicemodules/tapi/service/api/TapiServiceManager;
''',
        '''    .line 395
    :cond_d
    goto :cond_e

    iget-object v0, v1, Lcom/sec/internal/ims/servicemodules/ServiceModuleManager;->mTapiServiceManager:Lcom/sec/internal/ims/servicemodules/tapi/service/api/TapiServiceManager;
''',
    ),
    # --- VoPS on the GSI comes only from the LTE attach flags carried in the
    # AOSP ServiceState. Egyptian carriers that do provide VoLTE over the IMS
    # APN commonly advertise "VoPS not supported" there (Etisalat EG reports
    # mVopsSupport=3), which makes RegistrationGovernorBase.applyVoPsPolicy
    # drop every service with VOPS_OFF before any SIP attempt. Treat LTE/NR as
    # voice-over-PS capable and keep the platform value for legacy RATs.
    (
        r'com\sec\internal\helper\os\ServiceStateWrapper.smali',
        '''.method public getImsVoiceAvail()Z
    .locals 3

    .line 100
    iget-object v0, p0, Lcom/sec/internal/helper/os/ServiceStateWrapper;->mServiceState:Landroid/telephony/ServiceState;

    const/4 v1, 0x2

    const/4 v2, 0x1

    invoke-virtual {v0, v1, v2}, Landroid/telephony/ServiceState;->getNetworkRegistrationInfo(II)Landroid/telephony/NetworkRegistrationInfo;

    move-result-object v0

    .line 102
    .local v0, "nri":Landroid/telephony/NetworkRegistrationInfo;
    if-eqz v0, :cond_0

    invoke-virtual {v0}, Landroid/telephony/NetworkRegistrationInfo;->getDataSpecificInfo()Landroid/telephony/DataSpecificRegistrationInfo;

    move-result-object v1

    if-eqz v1, :cond_0
''',
        '''.method public getImsVoiceAvail()Z
    .locals 3

    .line 100
    invoke-virtual {p0}, Lcom/sec/internal/helper/os/ServiceStateWrapper;->getDataNetworkType()I

    move-result v0

    const/16 v1, 0xd

    if-ne v0, v1, :cond_lte_ca

    const/4 v0, 0x1

    return v0

    :cond_lte_ca
    const/16 v1, 0x13

    if-ne v0, v1, :cond_nr

    const/4 v0, 0x1

    return v0

    :cond_nr
    const/16 v1, 0x14

    if-ne v0, v1, :cond_aosp

    const/4 v0, 0x1

    return v0

    :cond_aosp
    iget-object v0, p0, Lcom/sec/internal/helper/os/ServiceStateWrapper;->mServiceState:Landroid/telephony/ServiceState;

    const/4 v1, 0x2

    const/4 v2, 0x1

    invoke-virtual {v0, v1, v2}, Landroid/telephony/ServiceState;->getNetworkRegistrationInfo(II)Landroid/telephony/NetworkRegistrationInfo;

    move-result-object v0

    .line 102
    .local v0, "nri":Landroid/telephony/NetworkRegistrationInfo;
    if-eqz v0, :cond_0

    invoke-virtual {v0}, Landroid/telephony/NetworkRegistrationInfo;->getDataSpecificInfo()Landroid/telephony/DataSpecificRegistrationInfo;

    move-result-object v1

    if-eqz v1, :cond_0
''',
    ),
    # --- Egyptian IMS networks answer the first REGISTER with 401 +
    # Security-Server (ipsec-3gpp). Samsung's stack then switches to SIP over
    # IPSec (TCP to the advertised port-c, e.g. 50600), which cannot work here:
    # the GSI's rild has no IMS IPsec support and the app has no NET_ADMIN to
    # install XFRM SAs, so CSeq 2 is black-holed and the registration dies with
    # 708 TimerF. Force isipsec=false for the UA profile: the stack then keeps
    # talking plain SIP/UDP on 5060, which these networks also accept.
    (
        r'com\sec\internal\ims\core\handler\secims\ResipRegistrationManager.smali',
        '''    :goto_10
    invoke-virtual {v0, v14}, Lcom/sec/internal/ims/core/handler/secims/UaProfile$Builder;->setIsIpSec(Z)Lcom/sec/internal/ims/core/handler/secims/UaProfile$Builder;
''',
        '''    :goto_10
    const/4 v14, 0x0

    invoke-virtual {v0, v14}, Lcom/sec/internal/ims/core/handler/secims/UaProfile$Builder;->setIsIpSec(Z)Lcom/sec/internal/ims/core/handler/secims/UaProfile$Builder;
''',
    ),
]


def _default_for(ret, reg):
    if ret == 'V':
        return []
    if ret in ('J', 'D'):
        return ['    const-wide/16 %s, 0x0' % reg]
    # objects/arrays -> null, everything else (Z/B/S/C/I/F) -> 0
    return ['    const/4 %s, 0x0' % reg]


def _wrap_file(path):
    with open(path, encoding='utf-8', newline='') as f:
        raw = f.read()
    crlf = '\r\n' in raw
    text = raw.replace('\r\n', '\n')
    lines = text.split('\n')
    out = []
    i = 0
    n = len(lines)
    counter = 0
    changed = 0
    while i < n:
        line = lines[i]
        m = INVOKE_LINE.match(line)
        already = i > 0 and ALREADY_WRAPPED.match(lines[i - 1])
        if not (m and m.group(2) in MISSING_FRAMEWORK) or already:
            out.append(line)
            i += 1
            continue

        counter += 1
        tag = counter
        indent = m.group(1) or '    '
        target = m.group(2)
        catch_type = MISSING_FRAMEWORK[target]
        # gather the invoke, blank lines, and an optional move-result
        block = [line]
        j = i + 1
        reg = None
        ret = m.group(3).rsplit(')', 1)[1].strip()
        scan = j
        while scan < n and lines[scan].strip() == '':
            scan += 1
        if scan < n:
            mr = MOVE_RESULT.match(lines[scan])
            if mr:
                reg = mr.group(1)
                block.extend(lines[j:scan + 1])
                j = scan + 1
        if reg is None and ret != 'V':
            # no move-result consumed: still wrap to swallow the error
            out.append('%s:try_start_fw%d' % (indent, tag))
            out.extend(block)
            out.append('%s:try_end_fw%d' % (indent, tag))
            out.append('%s.catch %s {:try_start_fw%d .. :try_end_fw%d} :catch_fw%d'
                       % (indent, catch_type, tag, tag, tag))
            out.append('%s:after_fw%d' % (indent, tag))
            i = j
            changed += 1
            continue

        out.append('%s:try_start_fw%d' % (indent, tag))
        out.extend(block)
        out.append('%s:try_end_fw%d' % (indent, tag))
        out.append('%s.catch %s {:try_start_fw%d .. :try_end_fw%d} :catch_fw%d'
                   % (indent, catch_type, tag, tag, tag))
        out.append('%sgoto :after_fw%d' % (indent, tag))
        out.append('')
        out.append('%s:catch_fw%d' % (indent, tag))
        out.extend(_default_for(ret, reg))
        out.append('')
        out.append('%s:after_fw%d' % (indent, tag))
        i = j
        changed += 1

    if not changed:
        return 0
    text = '\n'.join(out)
    if crlf:
        text = text.replace('\n', '\r\n')
    with open(path, 'w', encoding='utf-8', newline='') as f:
        f.write(text)
    return changed


def replace_missing_fields(root=ROOT):
    total = 0
    files = 0
    for dirpath, _dirs, names in os.walk(root):
        for fn in names:
            if not fn.endswith('.smali'):
                continue
            path = os.path.join(dirpath, fn)
            with open(path, encoding='utf-8', newline='') as f:
                raw = f.read()
            crlf = '\r\n' in raw
            lines = raw.replace('\r\n', '\n').split('\n')
            changed = 0
            for i, line in enumerate(lines):
                m = FIELD_GET.match(line)
                if not m:
                    continue
                target = m.group(3)
                if target in FIELD_ALIASES:
                    lines[i] = line.replace(target + ':' + m.group(4),
                                            FIELD_ALIASES[target] + ':' + m.group(4))
                    changed += 1
                    continue
                if target not in MISSING_FIELDS:
                    continue
                indent, reg, ftype = m.group(1), m.group(2), m.group(4)
                if ftype in ('J', 'D'):
                    lines[i] = '%sconst-wide/16 %s, 0x0' % (indent, reg)
                else:
                    lines[i] = '%sconst/4 %s, 0x0' % (indent, reg)
                changed += 1
            if changed:
                text = '\n'.join(lines)
                if crlf:
                    text = text.replace('\n', '\r\n')
                with open(path, 'w', encoding='utf-8', newline='') as f:
                    f.write(text)
                total += changed
                files += 1
    if total:
        print('replaced %d missing-field read(s) in %d file(s)' % (total, files))
    else:
        print('missing-field reads already replaced')
    return total


def wrap_missing_framework(root=ROOT):
    total = 0
    files = 0
    for dirpath, _dirs, names in os.walk(root):
        for fn in names:
            if not fn.endswith('.smali'):
                continue
            c = _wrap_file(os.path.join(dirpath, fn))
            if c:
                total += c
                files += 1
    if total:
        print('wrapped %d missing-framework call(s) in %d file(s)' % (total, files))
    else:
        print('missing-framework calls already wrapped')
    return total


def apply(root=ROOT):
    keep_ipsec = os.environ.get('A21S_KEEP_IPSEC') == '1'
    ok = 0
    for rel, old, new in PATCHES:
        path = os.path.join(root, rel.replace('\\', os.sep))
        if not os.path.exists(path):
            print('MISSING %s' % rel)
            continue
        with open(path, encoding='utf-8', newline='') as f:
            raw = f.read()
        crlf = '\r\n' in raw
        text = raw.replace('\r\n', '\n')
        if keep_ipsec and 'setIsIpSec' in new:
            if new in text:
                text = text.replace(new, old, 1)
                if crlf:
                    text = text.replace('\n', '\r\n')
                with open(path, 'w', encoding='utf-8', newline='') as f:
                    f.write(text)
                print('reverted ipsec patch %s' % rel)
            else:
                print('ipsec patch skipped %s' % rel)
            ok += 1
            continue
        if new in text:
            print('already %s' % rel)
            ok += 1
            continue
        if old not in text:
            print('NO MATCH %s' % rel)
            continue
        text = text.replace(old, new, 1)
        if crlf:
            text = text.replace('\n', '\r\n')
        with open(path, 'w', encoding='utf-8', newline='') as f:
            f.write(text)
        print('patched %s' % rel)
        ok += 1
    wrap_missing_framework(root)
    replace_missing_fields(root)
    return ok, len(PATCHES)


if __name__ == '__main__':
    a, b = apply()
    print('%d/%d patches applied' % (a, b))
    sys.exit(0 if a == b else 1)
