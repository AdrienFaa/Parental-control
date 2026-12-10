# ONNX Runtime appelle ses classes Java depuis le code natif (JNI) : R8 ne doit ni les retirer ni les renommer.
-keep class ai.onnxruntime.** { *; }
