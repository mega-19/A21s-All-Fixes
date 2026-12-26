#!/system/bin/sh
echo '=== ip rule ==='
ip rule
echo '=== ip -6 route table all (default/IMS) ==='
ip -6 route show table all | grep -E 'default|rmnet' | head -30
echo '=== networks ==='
cmd connectivity active-request 2>&1 | head -60
echo DONE
