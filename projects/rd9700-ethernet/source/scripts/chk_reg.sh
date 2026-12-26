#!/system/bin/sh
ls -lh /data/local/tmp/phh_in2.txt
echo '=== PHH tail ==='
grep PHH /data/local/tmp/phh_in2.txt | tail -50
echo '=== xfrm ==='
ip xfrm state | grep -c spi
echo DONE
