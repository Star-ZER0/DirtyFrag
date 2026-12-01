# Keep native method names — exp.c binds to them via JNI.
-keepclasseswithmembernames class * {
    native <methods>;
}

# view binding generates cc.star0.weardirtyfrag.databinding.* referenced reflectively.
-keep class cc.star0.weardirtyfrag.** { *; }
-keep class cc.star0.weardirtyfrag.databinding.** { *; }

# Keep click-handler wiring used by Material components.
-keepclassmembers class * {
    void *Click(...);
}

# df.d2.Harness is entered by app_process, not by app code: the launcher names the class in
# argv and app_process is pointed at this APK, so R8 sees no reference to any of it. Without
# this the vault writer is silently shrunk out of a release build.
-keep class df.d2.** { *; }
-dontwarn df.d2.**

-dontwarn cc.star0.weardirtyfrag.**