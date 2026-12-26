# ONNX Runtime (natural Tamil voice): its native code finds these classes, constructors and fields by name over JNI,
# so R8 must not rename or remove them. The AAR's own rules only keep the telemetry classes.
-keep class ai.onnxruntime.** { *; }
