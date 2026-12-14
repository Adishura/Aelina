# R8 shrinks, optimises and obfuscates the release build (see app/build.gradle.kts).

# Vosk (hearing) talks to its native library through JNA, which looks classes up by name.
-keep class com.sun.jna.** { *; }
-keep class * implements com.sun.jna.** { *; }
-keep class org.vosk.** { *; }
-dontwarn java.awt.**
-dontwarn com.sun.jna.**

# sherpa-onnx (voice) reads these config classes field by field from native code.
-keep class com.k2fsa.sherpa.onnx.** { *; }

# LiteRT-LM (knowledge core) calls back into its Kotlin classes from native code.
-keep class com.google.ai.edge.litertlm.** { *; }
-dontwarn com.google.ai.edge.litertlm.**

# Everything else: flatten packages and widen access so R8 can inline and merge more.
-repackageclasses ''
-allowaccessmodification

# Drop Kotlin's run-time null checks on parameters and platform values; the compiler already
# guarantees them inside the app. Smaller and slightly faster code.
-assumenosideeffects class kotlin.jvm.internal.Intrinsics {
    public static void checkParameterIsNotNull(...);
    public static void checkNotNullParameter(...);
    public static void checkExpressionValueIsNotNull(...);
    public static void checkNotNullExpressionValue(...);
    public static void checkReturnedValueIsNotNull(...);
    public static void checkFieldIsNotNull(...);
}

# Drop debug and verbose logging from the release build (warnings and errors stay).
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}

# Keep file and line numbers so the crash note on the Ask screen points at real code.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
