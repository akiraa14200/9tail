# GeckoView uses JNI and reflection internally. Preserve its required entry points.
-keep class org.mozilla.geckoview.** { *; }
-dontwarn org.mozilla.geckoview.**

# SnakeYAML contains optional JavaBeans introspection support. Android does not
# provide java.beans; GeckoView does not require this optional desktop-JVM path.
-dontwarn java.beans.**
