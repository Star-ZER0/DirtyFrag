# Keep native method names — exp.c binds to them via JNI.
-keepclasseswithmembernames class * {
    native <methods>;
}

# df.d2.Harness is entered by app_process, not by app code: the launcher names the class in
# argv and app_process is pointed at this APK, so R8 sees no reference to any of it. Without
# this the vault writer is silently shrunk out of a release build.
-keep class df.d2.** { *; }
-dontwarn df.d2.**

# The entry-point class (MainActivity + the Compose UI tree) is reachable from
# the manifest, so R8 keeps what it needs; no package-wide keep any more — the
# old View-UI rule (-keep cc.star0.wear.dirtyfrag.**) kept every generated
# getter/setter alive for no benefit.

# cnwearoverlay's injected runtime writes HapticConstants fields
# reflectively; its consumer rules (META-INF/proguard/cnwearoverlay-runtime.pro)
# carry the -keep side. These -dontwarn lines cover the vendor-referenced
# constants the runtime probes for and never finds on stock Wear builds.
-dontwarn cc.star0.wear.**
-dontwarn com.google.wear.**
-dontwarn com.huawei.**
-dontwarn android.os.linearmotorvibrator.**
