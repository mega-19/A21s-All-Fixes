import sys, zipfile, os

def main():
    src_apk, out_apk = sys.argv[1], sys.argv[2]
    dex_files = sys.argv[3:]
    zin = zipfile.ZipFile(src_apk)
    names = zin.namelist()
    idxs = []
    for n in names:
        if n.startswith('classes') and n.endswith('.dex'):
            mid = n[len('classes'):-len('.dex')]
            idxs.append(int(mid) if mid else 1)
    nxt = (max(idxs) + 1) if idxs else 1
    zout = zipfile.ZipFile(out_apk, 'w', zipfile.ZIP_DEFLATED)
    for item in zin.infolist():
        zout.writestr(item, zin.read(item.filename))
    zin.close()
    for d in dex_files:
        if not os.path.isfile(d):
            print('skip missing dex:', d)
            continue
        arc = 'classes.dex' if nxt == 1 else 'classes%d.dex' % nxt
        zout.write(d, arc)
        print('added', d, '->', arc)
        nxt += 1
    zout.close()
    print('merged ->', out_apk)

if __name__ == '__main__':
    main()
