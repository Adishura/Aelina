# R8 shrinks, optimises and obfuscates the release build (see app/build.gradle.kts).
-repackageclasses ''
-allowaccessmodification

# sherpa-onnx (voice) reads these config classes field by field from native code.
-keep class com.k2fsa.sherpa.onnx.** { *; }
