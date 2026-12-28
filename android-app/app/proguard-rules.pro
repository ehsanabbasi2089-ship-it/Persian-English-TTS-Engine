# Preserve ONNX Runtime classes used by JNI/reflection.
-keep class ai.onnxruntime.** { *; }
# Keep app classes referenced by native JNI and Android service declarations.
-keep class com.ehsanabbasi.persianenglishtts.** { *; }
