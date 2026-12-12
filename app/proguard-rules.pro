# Vosk talks to its native library through JNA, which looks classes up by name.
-keep class com.sun.jna.** { *; }
-keep class * implements com.sun.jna.** { *; }
-keep class org.vosk.** { *; }
-dontwarn java.awt.**
-dontwarn com.sun.jna.**

-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# sherpa-onnx (Caelus's voice) calls back into these classes from native code.
-keep class com.k2fsa.sherpa.onnx.** { *; }

# LiteRT-LM (knowledge core) calls back into its Kotlin classes from native code and uses Gson.
-keep class com.google.ai.edge.litertlm.** { *; }
-dontwarn com.google.ai.edge.litertlm.**
