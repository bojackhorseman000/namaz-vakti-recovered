"""Overlay Wear OS on the generated v52 Android project. Run from project root."""
from pathlib import Path
import shutil
import re

source = Path(__file__).resolve().parent
root = Path.cwd()
java = root / "app/src/main/java/com/turkhunmete/namazvakti"
settings = root / "settings.gradle"
gradle = root / "app/build.gradle"
activity = java / "MainActivity.java"
html = root / "app/src/main/assets/index.html"
for p in (settings, gradle, activity, html):
    if not p.is_file():
        raise SystemExit("Missing generated project file: " + str(p))

def replace_once(text, before, after):
    if text.count(before) != 1:
        raise SystemExit("Expected exactly one generated anchor: " + before)
    return text.replace(before, after, 1)

s = settings.read_text(encoding="utf-8")
if "include ':wear'" not in s:
    s = replace_once(s, "include ':app'", "include ':app'\ninclude ':wear'")
g = gradle.read_text(encoding="utf-8")
dependency = "implementation 'com.google.android.gms:play-services-wearable:19.0.0'"
if dependency not in g:
    g += "\ndependencies { " + dependency + " }\n"
g = re.sub(r"versionCode\s+52\b", "versionCode 53", g, count=1)
g = g.replace("versionName '1.0.52-confirming-notifications'", "versionName '1.0.53-wear-sync'")
a = activity.read_text(encoding="utf-8")
if '"WearSync"' not in a:
    anchor = 'webView.addJavascriptInterface(new AndroidNotifyBridge(), "AndroidNotify");'
    a = replace_once(a, anchor, anchor + '\n        webView.addJavascriptInterface(new WearSyncBridge(this), "WearSync");')
h = html.read_text(encoding="utf-8")
if "__wearSyncV1" not in h:
    script = "<script>\n" + (source / "phone/snapshot.js").read_text(encoding="utf-8") + "\n</script>\n"
    h = replace_once(h, "</body>", script + "</body>")
# All anchors checked before changing the generated project.
settings.write_text(s, encoding="utf-8")
gradle.write_text(g, encoding="utf-8")
activity.write_text(a, encoding="utf-8")
html.write_text(h, encoding="utf-8")
shutil.copy2(source / "phone/WearSyncBridge.java", java / "WearSyncBridge.java")
shutil.copytree(source / "wear", root / "wear", dirs_exist_ok=True)
print("Wear OS overlay installed: :app + :wear")
