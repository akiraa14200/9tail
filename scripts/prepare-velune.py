#!/usr/bin/env python3
from pathlib import Path
import re
import shutil
import sys

ROOT = Path(__file__).resolve().parents[1]
VELUNE = ROOT / "Velune"
APP = VELUNE / "app"
MANIFEST = APP / "src" / "main" / "AndroidManifest.xml"
SOURCE_ROOT = ROOT / "orb" / "src" / "main" / "kotlin"
TARGET_ROOT = APP / "src" / "main" / "kotlin"

if not (VELUNE / "settings.gradle.kts").is_file():
    sys.exit("Velune submodule is missing. Run: git submodule update --init --recursive")
if not MANIFEST.is_file():
    sys.exit("Velune AndroidManifest.xml was not found.")

# The upstream source snapshot includes gradlew and its JAR but omits the
# wrapper properties file. AGP 9.1.1 requires Gradle 9.3.1.
WRAPPER_DIR = VELUNE / "gradle" / "wrapper"
WRAPPER_DIR.mkdir(parents=True, exist_ok=True)
WRAPPER_PROPERTIES = WRAPPER_DIR / "gradle-wrapper.properties"
# Velune enables AGP locale-config generation. Its default (unqualified)\n# strings are English, so declare that locale for the resource merger.\nRESOURCE_PROPERTIES = APP / "src" / "main" / "res" / "resources.properties"\nRESOURCE_PROPERTIES.parent.mkdir(parents=True, exist_ok=True)\nif not RESOURCE_PROPERTIES.exists():\n    RESOURCE_PROPERTIES.write_text("unqualifiedResLocale=en-US\\n", encoding="utf-8")\n\nif not WRAPPER_PROPERTIES.exists():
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

for source in SOURCE_ROOT.rglob("*.kt"):
    target = TARGET_ROOT / source.relative_to(SOURCE_ROOT)
    target.parent.mkdir(parents=True, exist_ok=True)
    shutil.copy2(source, target)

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
