# 📺 Lightweight Android TV Launcher

Launcher minimalista, sin publicidad y de ultra bajo consumo para **Android TV / Google TV**, construido con **Kotlin + Jetpack Compose** y pensado para televisores con recursos limitados.

![Captura de Lean Android TV Launcher](docs/screenshot.png)

## ✨ Características principales

- **Interfaz limpia para control remoto (D-Pad)**: navegación fluida por grilla de aplicaciones instaladas sin banners ni recomendaciones forzadas.
- **Ordenamiento y ocultamiento de apps**: personalización rápida desde menú contextual.

## 🛠️ Stack tecnológico

- **Lenguaje / UI**: Kotlin, Jetpack Compose for TV, Material 3
- **Build**: Gradle (Kotlin DSL)
- **Utilidades**: ADB (`deploy.sh`, `debloat_tv.sh`)

## 🚀 Compilación e instalación

```bash
# Ejecutar tests unitarios
./gradlew testDebugUnitTest

# Compilar APK debug
./gradlew assembleDebug

# Desplegar por ADB
./deploy.sh
```

## 📜 Atribuciones y Licencias de Terceros

Este proyecto se distribuye bajo licencia [MIT](LICENSE) e incluye **Gradle Wrapper** (`gradle/wrapper/gradle-wrapper.jar`) bajo licencia **Apache-2.0**, además de dependencias AndroidX / Jetpack Compose (**Apache-2.0**).
