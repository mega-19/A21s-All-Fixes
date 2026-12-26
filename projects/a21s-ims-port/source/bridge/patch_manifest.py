import sys

path = sys.argv[1]
text = open(path, encoding='utf-8').read()
changed = False

# MODIFY_AUDIO_SETTINGS: bridge needs it to switch the audio mode to
# MODE_IN_COMMUNICATION during IMS calls (Samsung media must be routed
# through the communication paths, not the modem incall paths).
perm = '    <uses-permission android:name="android.permission.MODIFY_AUDIO_SETTINGS"/>\n'
if 'android.permission.MODIFY_AUDIO_SETTINGS' not in text:
    if '<application' not in text:
        print('no <application> found in ' + path)
        raise SystemExit(1)
    text = text.replace('    <application', perm + '    <application', 1)
    changed = True

svc = ('        <service android:exported="true" '
       'android:name="com.sec.internal.ims.bridge.AospImsService" '
       'android:permission="android.permission.BIND_IMS_SERVICE" android:singleUser="true">\n'
       '            <intent-filter>\n'
       '                <action android:name="android.telephony.ims.ImsService"/>\n'
       '                <category android:name="android.intent.category.DEFAULT"/>\n'
       '            </intent-filter>\n'
       '        </service>\n')
if 'AospBridgeService' not in text and 'AospImsService' not in text:
    if '</application>' not in text:
        print('no </application> found in ' + path)
        raise SystemExit(1)
    text = text.replace('    </application>', svc + '    </application>', 1)
    changed = True

if changed:
    open(path, 'w', encoding='utf-8', newline='\n').write(text)
    print('patched:', path)
else:
    print('already patched:', path)
