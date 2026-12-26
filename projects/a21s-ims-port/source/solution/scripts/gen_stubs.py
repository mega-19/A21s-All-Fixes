"""Generate minimal smali stubs for classes the ported IMS app needs but the
GSI framework does not provide.

Only member signatures that are actually referenced by the ported code are
emitted, so the resulting classes link and verify; their bodies return neutral
values.  A handful of classes that need real behaviour live in
D:\\a21s_port\\shims\\src (Java) instead.
"""
import os, re, sys, collections

MISSING = r'D:\a21s_port\missing_classes2.txt'
TREES = [r'D:\a21s_port\build\imsservice_test\smali',
         r'D:\a21s_port\decode\smali_imsmanager',
         r'D:\a21s_port\decode\smali_imscommon']
OUT = r'D:\a21s_port\stubs_smali'

missing = {l.strip() for l in open(MISSING, encoding='utf-8') if l.strip()}

invoke_re = re.compile(r'^\s*invoke-([a-z/-]+)\s+\{[^}]*\},\s*(L[^;]+;)->([\w$<>]+)(\([^)]*\)\S+)')
field_re = re.compile(r'^\s*([is])(get|put)(?:-[a-z0-9]+)?(?:/[\w-]+)?\s+[vp]\d+(?:,\s*[vp]\d+)*,\s*(L[^;]+;)->([\w$<>]+):(\S+)')
impl_re = re.compile(r'^\s*\.implements\s+(L[^;]+;)')
super_re = re.compile(r'^\s*\.super\s+(L[^;]+;)')
catch_re = re.compile(r'^\s*\.catch\s+(L[^;]+;)')

methods = collections.defaultdict(set)     # (cls, name, desc, static)
fields = collections.defaultdict(set)      # (cls, name, typ, static)
interfaces = set()
throwables = set()

for tree in TREES:
    for dp, _, fns in os.walk(tree):
        for fn in fns:
            if not fn.endswith('.smali'):
                continue
            for line in open(os.path.join(dp, fn), encoding='utf-8', errors='ignore'):
                m = impl_re.match(line)
                if m:
                    interfaces.add(m.group(1))
                    continue
                m = catch_re.match(line)
                if m:
                    throwables.add(m.group(1))
                    continue
                m = invoke_re.match(line)
                if m:
                    op, cls, name, desc = m.groups()
                    if cls in missing and name not in ('<clinit>',):
                        if op.startswith('interface'):
                            interfaces.add(cls)
                        static = op.startswith('static')
                        if name == '<init>':
                            methods[(cls, name, desc, False)].add(desc)
                        else:
                            methods[(cls, name, desc, static)].add(desc)
                    continue
                m = field_re.match(line)
                if m:
                    kind, cls, name, typ = m.group(1), m.group(3), m.group(4), m.group(5)
                    if cls in missing:
                        fields[(cls, name, typ, kind == 's')].add(typ)


# AIDL stubs (X$Stub) must also implement X, otherwise their subclasses fail
# verification when a method declares the interface as its return type. Any
# X$Stub in the missing set implies X exists in the stock jar, so make sure X
# is emitted as an interface.
for _cls in list(missing):
    if _cls.endswith('$Stub;'):
        _parent = _cls[:-len('$Stub;')] + ';'
        if _parent in missing:
            interfaces.add(_parent)


def default_body(desc: str):
    ret = desc[desc.rindex(')') + 1:]
    if ret == 'V':
        return ['    return-void']
    if ret in ('J', 'D'):
        return ['    const-wide/16 v0, 0x0', '    return-wide v0']
    if ret.startswith('L') or ret.startswith('['):
        return ['    const/4 v0, 0x0', '    return-object v0']
    return ['    const/4 v0, 0x0', '    return v0']


# Stubs whose static fields need real values for the caller to work. Each entry
# is (field, type, URI string); a <clinit> assigning Uri.parse(<string>) is
# emitted so the ported code does not dereference a null constant.
STUB_STATIC_URIS = {
    'Lcom/gsma/services/rcs/CommonServiceConfiguration$Settings;': [
        ('CONTENT_URI', 'Landroid/net/Uri;', 'content://com.gsma.services.rcs.settings'),
    ],
}


def emit_class(cls):
    path = cls[1:-1].replace('/', os.sep) + '.smali'
    name = cls[1:-1]
    is_iface = cls in interfaces
    is_stub = cls[:-1].endswith('$Stub')
    lines = []
    if is_iface:
        lines.append('.class public interface abstract %s' % cls)
    elif is_stub:
        lines.append('.class public %s' % cls)
    else:
        lines.append('.class public %s' % cls)
    if is_stub:
        lines.append('.super Landroid/os/Binder;')
        lines.append('.implements Landroid/os/IInterface;')
        parent = cls[:-len('$Stub;')] + ';'
        if parent in interfaces:
            lines.append('.implements %s' % parent)
    elif cls in throwables and not is_iface:
        lines.append('.super Ljava/lang/Exception;')
    else:
        lines.append('.super Ljava/lang/Object;')

    ctors = sorted({d for (c, n, d, s) in methods if c == cls and n == '<init>'})
    if is_iface:
        ctors = []

    flds = sorted({(n, t, s) for (c, n, t, s) in fields if c == cls})
    static_f = [f for f in flds if f[2]]
    inst_f = [f for f in flds if not f[2]]
    if static_f:
        lines.append('')
        for n, t, _ in static_f:
            lines.append('.field public static %s:%s' % (n, t))
    if inst_f:
        lines.append('')
        for n, t, _ in inst_f:
            lines.append('.field public %s:%s' % (n, t))

    static_uris = list(STUB_STATIC_URIS.get(cls, []))
    if not static_uris:
        # GSMA constants such as CapabilitiesLog.CONTENT_URI are normally backed
        # by the stock RCS provider; point every one of them at the small local
        # provider instead of leaving nulls that crash callers.
        for _n, _t, _s in static_f:
            if _n == 'CONTENT_URI' and _t == 'Landroid/net/Uri;':
                _slug = cls[1:-1].split('/')[-1].replace('$', '_').lower()
                static_uris.append((_n, _t, 'content://com.gsma.services.rcs/' + _slug))
    if static_uris:
        lines.append('')
        lines.append('.method static constructor <clinit>()V')
        lines.append('    .locals 1')
        for name, typ, value in static_uris:
            lines.append('    const-string v0, "%s"' % value)
            lines.append('    invoke-static {v0}, Landroid/net/Uri;->parse(Ljava/lang/String;)Landroid/net/Uri;')
            lines.append('    move-result-object v0')
            lines.append('    sput-object v0, %s->%s:%s' % (cls, name, typ))
        lines.append('    return-void')
        lines.append('.end method')

    # member methods grouped, deduplicated
    seen = set()
    mem = []
    for (c, n, d, s) in sorted(methods):
        if c != cls or n == '<init>' or n == '<clinit>':
            continue
        key = (n, d, s)
        if key in seen:
            continue
        seen.add(key)
        mem.append((n, d, s))
    if ctors or mem:
        lines.append('')
    for d in ctors:
        lines.append('.method public constructor <init>%s' % d)
        lines.append('    .locals 0')
        lines.append('    invoke-direct {p0}, Ljava/lang/Object;-><init>()V')
        lines.append('    return-void')
        lines.append('.end method')
        lines.append('')
    for n, d, s in mem:
        acc = 'public static' if s else 'public'
        if is_iface and not s:
            lines.append('.method public abstract %s%s' % (n, d))
            lines.append('.end method')
        else:
            lines.append('.method %s %s%s' % (acc, n, d))
            lines.append('    .locals 1')
            lines.extend(default_body(d))
            lines.append('.end method')
        lines.append('')
    return path, '\n'.join(lines).rstrip() + '\n'


if os.path.isdir(OUT):
    for dp, _, fns in os.walk(OUT):
        for fn in fns:
            os.remove(os.path.join(dp, fn))

count = 0
for cls in sorted(missing):
    rel, text = emit_class(cls)
    full = os.path.join(OUT, rel)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, 'w', encoding='utf-8', newline='\n') as f:
        f.write(text)
    count += 1

print('generated %d stub classes' % count)
print('interfaces: %d, throwables: %d' % (len(interfaces & missing), len(throwables & missing)))
