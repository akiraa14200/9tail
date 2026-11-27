# GeckoView uses JNI and reflection internally. Preserve its required entry points.
-keep class org.mozilla.geckoview.** { *; }
-dontwarn org.mozilla.geckoview.**
