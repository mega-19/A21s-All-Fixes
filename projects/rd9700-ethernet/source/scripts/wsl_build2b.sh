#!/bin/bash
export DEBIAN_FRONTEND=noninteractive
apt-get install -y -qq gcc > /tmp/aptgcc.log 2>&1; echo "apt gcc rc=$?"
gcc --version | head -1
bash /mnt/c/Users/hmadh/AppData/Local/Temp/opencode/wsl_build2.sh
