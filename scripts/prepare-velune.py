#!/usr/bin/env python3
from pathlib import Path
import re
import shutil
import sys

ROOT = Path(__file__).resolve().parents[1]
VELUNE = ROOT / "Velune"
APP = VELUNE / "app"
MANIFEST = APP / "src" / "main" / "AndroidManifest.xml"
GRADLE_BUILD = APP / "build.gradle.kts"
SOURCE_ROOT = ROOT / "orb" / "src" / "main" / "kotlin"
TARGET_ROOT = APP / "src" / "main" / "kotlin"

if not (VELUNE / "settings.gradle.kts").is_file():
    sys.exit("Velune submodule is missing. Run: git submodule update --init --recursive")
if not MANIFEST.is_file():
    sys.exit("Velune AndroidManifest.xml was not found.")
if not GRADLE_BUILD.is_file():
    sys.exit("Velune app/build.gradle.kts was not found.")

# The upstream source snapshot includes gradlew and its JAR but omits the
# wrapper properties file. AGP 9.1.1 requires Gradle 9.3.1.
WRAPPER_DIR = VELUNE / "gradle" / "wrapper"
WRAPPER_DIR.mkdir(parents=True, exist_ok=True)
WRAPPER_PROPERTIES = WRAPPER_DIR / "gradle-wrapper.properties"
# Velune enables AGP locale-config generation. Its default (unqualified)
# strings are English, so declare that locale for the resource merger.
RESOURCE_PROPERTIES = APP / "src" / "main" / "res" / "resources.properties"
RESOURCE_PROPERTIES.parent.mkdir(parents=True, exist_ok=True)
if not RESOURCE_PROPERTIES.exists():
    RESOURCE_PROPERTIES.write_text("unqualifiedResLocale=en-US\n", encoding="utf-8")

if not WRAPPER_PROPERTIES.exists():
    WRAPPER_PROPERTIES.write_text(
        "distributionBase=GRADLE_USER_HOME\n"
        "distributionPath=wrapper/dists\n"
        "distributionUrl=https\\://services.gradle.org/distributions/gradle-9.3.1-bin.zip\n"
        "networkTimeout=10000\n"
        "validateDistributionUrl=true\n"
        "zipStoreBase=GRADLE_USER_HOME\n"
        "zipStorePath=wrapper/dists\n",
        encoding="utf-8",
    )

# Preserve Velune's own release key when supplied. For CI builds without
# the private upstream keystore, use Android's standard debug key so the
# release-optimized APK is still signed and can be installed for testing.
gradle_text = GRADLE_BUILD.read_text(encoding="utf-8")
release_signing = '            signingConfig = signingConfigs.getByName("release")'
fallback_signing = '''            signingConfig = if (file("keystore/release.keystore").exists()) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }'''
if release_signing in gradle_text:
    gradle_text = gradle_text.replace(release_signing, fallback_signing, 1)
elif fallback_signing not in gradle_text:
    sys.exit("Could not find Velune release signing assignment to configure CI fallback.")
GRADLE_BUILD.write_text(gradle_text, encoding="utf-8")

for source in SOURCE_ROOT.rglob("*.kt"):
    target = TARGET_ROOT / source.relative_to(SOURCE_ROOT)
    target.parent.mkdir(parents=True, exist_ok=True)
    shutil.copy2(source, target)

# SettingsScreen must resolve its Hilt ViewModel from the current Compose
# ViewModelStoreOwner, not by assuming LocalContext is an Activity. This keeps
# the screen usable in both the normal Activity and a future overlay host that
# provides its own lifecycle/ViewModel owners.
settings_screen = TARGET_ROOT / "com" / "nikhil" / "yt" / "ui" / "screens" / "settings" / "SettingsScreen.kt"
if not settings_screen.is_file():
    sys.exit("Velune SettingsScreen.kt was not found.")
settings_text = settings_screen.read_text(encoding="utf-8")
activity_bound_lookup = "hiltViewModel(context as androidx.activity.ComponentActivity)"
owner_aware_lookup = "hiltViewModel()"
if activity_bound_lookup in settings_text:
    settings_text = settings_text.replace(activity_bound_lookup, owner_aware_lookup, 1)
elif owner_aware_lookup not in settings_text:
    sys.exit("Could not find the expected SettingsScreen Hilt ViewModel lookup.")
settings_screen.write_text(settings_text, encoding="utf-8")

text = MANIFEST.read_text(encoding="utf-8")

for permission in (
    "android.permission.SYSTEM_ALERT_WINDOW",
    "android.permission.FOREGROUND_SERVICE_SPECIAL_USE",
):
    if permission not in text:
        text = text.replace(
            "    <application",
            f'    <uses-permission android:name="{permission}" />\n\n    <application',
            1,
        )

main_activity = re.search(
    r'(<activity\b(?=[^>]*android:name=".MainActivity")[\s\S]*?</activity>)',
    text,
)
if not main_activity:
    sys.exit("Could not find Velune MainActivity declaration in the manifest.")

main_block = main_activity.group(1)
main_block = re.sub(
    r'\s*<action android:name="android.intent.action.MAIN"\s*/>',
    "",
    main_block,
)
main_block = re.sub(
    r'\s*<category android:name="android.intent.category.LAUNCHER"\s*/>',
    "",
    main_block,
)
text = text[:main_activity.start()] + main_block + text[main_activity.end():]

if 'android:name=".orb.OrbHomeActivity"' not in text:
    additions = """
        <activity
            android:name=".orb.OrbHomeActivity"
            android:exported="true"
            android:theme="@style/Theme.VeluneApp">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>

        <service
            android:name=".orb.MusicOrbService"
            android:exported="false"
            android:foregroundServiceType="specialUse">
            <property
                android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE"
                android:value="Floating music playback controls" />
        </service>
"""
    text = text.replace("    </application>", additions + "    </application>", 1)

MANIFEST.write_text(text, encoding="utf-8")
print("Prepared Velune with the orb-first launcher and floating music controller.")
