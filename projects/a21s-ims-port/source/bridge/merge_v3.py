import sys, zipfile, os

# Usage: merge_v3.py <unsigned.apk> <good.apk> <out.apk> <shims.dex> <shadow.dex> <gen.dex> <bridge.dex>
unsigned_apk, good_apk, out_apk = sys.argv[1], sys.argv[2], sys.argv[3]
shims_dex, shadow_dex, gen_dex, bridge_dex = sys.argv[4:8]

zg = zipfile.ZipFile(good_apk)
stock_a = zg.read('classes3.dex')
stock_b = zg.read('classes4.dex')
stock_c = zg.read('classes7.dex')
zg.close()

zu = zipfile.ZipFile(unsigned_apk)
main_dex = zu.read('classes.dex')

# Order must match the proven pre-bridge APK layout (shadow dex first so its
# classes win), with the bridge dex appended last.
order = [
    ('classes.dex', open(shadow_dex, 'rb').read()),
    ('classes2.dex', main_dex),
    ('classes3.dex', stock_a),
    ('classes4.dex', stock_b),
    ('classes5.dex', open(shims_dex, 'rb').read()),
    ('classes6.dex', open(gen_dex, 'rb').read()),
    ('classes7.dex', stock_c),
    ('classes8.dex', open(bridge_dex, 'rb').read()),
]
for name, data in order:
    print(name, len(data), 'JsonNull=', b'JsonNull' in data)

zout = zipfile.ZipFile(out_apk, 'w', zipfile.ZIP_DEFLATED)
for item in zu.infolist():
    if item.filename.startswith('classes') and item.filename.endswith('.dex'):
        continue
    zout.writestr(item, zu.read(item.filename))
zu.close()
for name, data in order:
    zout.writestr(name, data, zipfile.ZIP_DEFLATED)
zout.close()
print('merged ->', out_apk, os.path.getsize(out_apk))
