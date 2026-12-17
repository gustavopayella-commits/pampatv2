from pathlib import Path

manifest = Path('src/frontend/android/app/src/main/AndroidManifest.xml')
text = manifest.read_text(encoding='utf-8')
permission = '<uses-permission android:name="android.permission.INTERNET" />'
if permission not in text:
    text = text.replace('<application', permission + '\n    <application', 1)
text = text.replace('<application', '<application android:usesCleartextTraffic="true"', 1)
manifest.write_text(text, encoding='utf-8')