# Reglas mínimas de R8/ProGuard para Carpincho TV Launcher

# Modelos y serialización JSON manual
-keep class org.json.** { *; }

# Coil 2.x (reflexión interna de decoders y fetchers)
-keepnames class coil.** { *; }
-dontwarn coil.**
