# GeckoView uses JNI and reflection internally. Preserve its required entry points.
-keep class org.mozilla.geckoview.** { *; }
-dontwarn org.mozilla.geckoview.**

# SnakeYAML contains optional JavaBeans introspection support. Android does not
# provide java.beans; GeckoView does not require this optional desktop-JVM path.
-dontwarn java.beans.**

# NewPipe's bundled Rhino engine references the desktop javax.script SPI.
# Android does not ship javax.script; NewPipe's Android JS execution path does
# not use this optional JSR-223 service-provider integration.
-dontwarn javax.script.**
