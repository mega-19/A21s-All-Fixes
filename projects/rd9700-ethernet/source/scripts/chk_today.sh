#!/system/bin/sh
echo '=== PHH lines today ==='
grep PHH /data/local/tmp/phh_in2.txt | head -20
echo '=== incoming/invite lines 12:xx ==='
grep -E '12:11|12:13|12:20' /data/local/tmp/phh_in2.txt | grep -i -E 'incoming|invite' | head -20
echo '=== xfrm count ==='
ip xfrm state | grep -c spi
echo '=== ims service ==='
cmd phone ims get-ims-service -s 0 -c me.phh.ims 2>&1 | head -5
echo DONE
