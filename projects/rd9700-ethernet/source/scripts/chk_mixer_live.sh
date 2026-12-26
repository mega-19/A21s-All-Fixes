#!/system/bin/sh
echo '=== tinymix ABOX/VSS/TXSE (idle) ==='
tinymix 2>/dev/null | grep -E 'ABOX (Sound|MCD_TXSE|MCD_RXSE|VSS|NSRC4|SIFM4|WDMA4 Width|WDMA4 Rate|AUDIO_DAMPER|BD_SRCCOM4)' | head -30
echo '=== tinymix mic/codec idle ==='
tinymix 2>/dev/null | grep -E 'INP_SEL|MIC1|MIC2|AMIC|ADCL Mixer|ADCR Mixer' | head -20
echo '=== audio policy voip/volte ==='
grep -r -i -E 'voip_call|volte_call|voice_call' /vendor/etc/audio_policy_configuration.xml 2>/dev/null | head -20
