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
    # The original full-screen launcher and overlay service are superseded by
    # MainActivity hosting the orb and Velune UI in one in-app Compose window.
    if source.name in {"OrbHomeActivity.kt", "MusicOrbService.kt"}:
        continue
    target = TARGET_ROOT / source.relative_to(SOURCE_ROOT)
    target.parent.mkdir(parents=True, exist_ok=True)
    shutil.copy2(source, target)

# Screens must resolve Hilt ViewModels from Compose's current
# ViewModelStoreOwner, not by assuming LocalContext is an Activity. The pinned
# Velune source has this Activity cast in several account/settings screens.
activity_bound_lookup = "hiltViewModel(context as androidx.activity.ComponentActivity)"
owner_aware_lookup = "hiltViewModel()"
replaced_activity_lookups = 0
for source in TARGET_ROOT.rglob("*.kt"):
    source_text = source.read_text(encoding="utf-8")
    count = source_text.count(activity_bound_lookup)
    if count:
        source.write_text(
            source_text.replace(activity_bound_lookup, owner_aware_lookup),
            encoding="utf-8",
        )
        replaced_activity_lookups += count
if replaced_activity_lookups != 4:
    sys.exit(
        "Expected 4 Activity-bound Hilt ViewModel lookups in pinned Velune source; "
        f"found {replaced_activity_lookups}."
    )

# Apply the 9 Tails product identity and simplify the Settings landing page.
settings_file = TARGET_ROOT / "com" / "nikhil" / "yt" / "ui" / "screens" / "settings" / "SettingsScreen.kt"
settings_source = settings_file.read_text(encoding="utf-8")

def remove_once(pattern: str, source: str, label: str) -> str:
    updated, count = re.subn(pattern, "", source, count=1, flags=re.S)
    if count != 1:
        sys.exit(f"Could not uniquely remove Settings element: {label} (matches={count}).")
    return updated

# Remove the account card from the Settings landing page, but leave core
# YouTube authentication and playback functionality elsewhere untouched.
settings_source = remove_once(
    r'\n\s*item\(key = "account"\) \{.*?\n\s*\}\n\s*\}\n',
    settings_source,
    "account card",
)
# Remove Content and About entries from the visible settings categories.
settings_source = remove_once(
    r'\n\s*PremiumSettingsItem\(\s*icon = painterResource\(R\.drawable\.language\),\s*title = stringResource\(R\.string\.content\),.*?\n\s*\),',
    settings_source,
    "Content setting",
)
settings_source = remove_once(
    r'\n\s*PremiumSettingsItem\(\s*icon = painterResource\(R\.drawable\.info\),\s*title = stringResource\(R\.string\.about\),.*?\n\s*\),',
    settings_source,
    "About setting",
)
# Remove the Discord and Integration quick links, keeping Music Together.
settings_source = remove_once(
    r'\n\s*SettingsIntegrationAction\(\s*icon = painterResource\(R\.drawable\.discord\),.*?\n\s*\),',
    settings_source,
    "Discord integration shortcut",
)
settings_source = remove_once(
    r'\n\s*SettingsIntegrationAction\(\s*icon = painterResource\(R\.drawable\.integration\),.*?\n\s*\),',
    settings_source,
    "Integration shortcut",
)
# Hide the integrations section entirely if it has no remaining actions except
# Music Together; Music Together remains accessible through its own settings route.
settings_source = settings_source.replace(
    'var integrationsVisible by remember { mutableStateOf(false) }',
    'var integrationsVisible by remember { mutableStateOf(false) }',
)
# Remove Discord-specific entries from the internal settings search index.
settings_source = re.sub(
    r'\n\s*PremiumSettingsItem\(\s*icon = painterResource\(R\.drawable\.discord\),.*?\n\s*\),',
    '',
    settings_source,
    flags=re.S,
)
settings_source = re.sub(
    r'\n\s*PremiumSettingsItem\(\s*icon = painterResource\(R\.drawable\.security\),\s*title = stringResource\(R\.string\.advanced_login\),.*?\n\s*\),',
    '',
    settings_source,
    flags=re.S,
)
settings_source = re.sub(
    r'\n\s*PremiumSettingsItem\(\s*icon = painterResource\(R\.drawable\.experiment\),\s*title = stringResource\(R\.string\.experimental_features\),.*?\n\s*\),',
    '',
    settings_source,
    flags=re.S,
)
settings_file.write_text(settings_source, encoding="utf-8")

# Rename the installed app label to 9 Tails without changing package IDs.
for strings_file in (APP / "src" / "main" / "res").glob("values*/strings.xml"):
    strings_text = strings_file.read_text(encoding="utf-8")
    strings_text = re.sub(
        r'(<string\s+name="app_name"[^>]*>).*?(</string>)',
        r'\g<1>9 Tails\g<2>',
        strings_text,
        count=1,
    )
    strings_file.write_text(strings_text, encoding="utf-8")

# Wrap the complete, original Velune Compose application in the compact
# in-app window host. The original Activity remains the owner of Hilt,
# lifecycle, Media3 playback, navigation, database and downloads.
main_activity_file = TARGET_ROOT / "com" / "nikhil" / "yt" / "MainActivity.kt"
main_source = main_activity_file.read_text(encoding="utf-8")
orb_import = "import com.nikhil.yt.orb.BrowserOrbHost"
if orb_import not in main_source:
    main_source = main_source.replace(
        "package com.nikhil.yt\n",
        "package com.nikhil.yt\n\n" + orb_import + "\n",
        1,
    )

velune_root = """            ) {
                BoxWithConstraints(
                    modifier ="""
if main_source.count(velune_root) != 1:
    sys.exit("Could not uniquely locate VeluneTheme's root BoxWithConstraints.")
main_source = main_source.replace(
    velune_root,
    """            ) {
                BrowserOrbHost {
                BoxWithConstraints(
                    modifier =""",
    1,
)
closing = """                }
            }
        }
    }

    private fun handleDeepLinkIntent"""
if main_source.count(closing) != 1:
    sys.exit("Could not uniquely locate the end of Velune's setContent block.")
main_source = main_source.replace(
    closing,
    """                }
                }
            }
        }
    }

    private fun handleDeepLinkIntent""",
    1,
)
main_activity_file.write_text(main_source, encoding="utf-8")

text = MANIFEST.read_text(encoding="utf-8")

# This is an in-app Compose window, not a system overlay.
# Strip legacy overlay permissions if present in the upstream manifest.
text = re.sub(
    r'\s*<uses-permission android:name="android.permission.(?:SYSTEM_ALERT_WINDOW|FOREGROUND_SERVICE_SPECIAL_USE)"\s*/>',
    "",
    text,
)

main_activity = re.search(
    r'(<activity\b(?=[^>]*android:name=".MainActivity")[\s\S]*?</activity>)',
    text,
)
if not main_activity:
    sys.exit("Could not find Velune MainActivity declaration in the manifest.")

main_block = main_activity.group(1)
if "android.intent.action.MAIN" not in main_block:
    launcher_filter = """
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
"""
    main_block = main_block.replace("</activity>", launcher_filter + "        </activity>", 1)
elif "android.intent.category.LAUNCHER" not in main_block:
    main_block = main_block.replace(
        "</activity>",
        '                <category android:name="android.intent.category.LAUNCHER" />\n            </intent-filter>\n        </activity>',
        1,
    )
text = text[:main_activity.start()] + main_block + text[main_activity.end():]

# The app has no system overlay or separate orb Activity.
text = re.sub(
    r'\s*<activity\b(?=[^>]*android:name=".orb.OrbHomeActivity")[\s\S]*?</activity>',
    "",
    text,
)
text = re.sub(
    r'\s*<service\b(?=[^>]*android:name=".orb.MusicOrbService")[\s\S]*?</service>',
    "",
    text,
)
MANIFEST.write_text(text, encoding="utf-8")
print("Prepared Velune MainActivity with the real music UI inside the in-app orb window.")
