#!/bin/bash
set -x
cd ~
mkdir -p samsung
cd samsung
python3 -c "import zipfile; zipfile.ZipFile('/mnt/c/Users/hmadh/AppData/Local/Temp/opencode/SM-A217F_CIS_12_Opensource.zip').extractall('.')"
ls -lh
mkdir -p kernel
tar -xzf Kernel.tar.gz -C kernel
echo "tar rc=$?"
ls kernel | head -20
find kernel -maxdepth 3 -name '*3830*defconfig' 2>/dev/null | head -5
find kernel -maxdepth 2 -name Makefile | head -3
echo SAM_EXTRACT_DONE
