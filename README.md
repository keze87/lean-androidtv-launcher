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

## 📲 Instalar con Obtainium

<p align="center">
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium%3A%2F%2Fapp%2F%257B%2522id%2522%253A%2522ar.carpincho.tvlauncher%2522%252C%2522url%2522%253A%2522https%253A%252F%252Fgithub.com%252Fkeze87%252Flean-androidtv-launcher%2522%252C%2522author%2522%253A%2522keze87%2522%252C%2522name%2522%253A%2522Carpincho%2520TV%2520Launcher%2522%252C%2522additionalSettings%2522%253A%2522%257B%255C%2522includePrereleases%255C%2522%253Atrue%257D%2522%257D">
    <img src="https://img.shields.io/badge/Obtainium-Instalar_APK-6D28D9?style=for-the-badge&logo=android&logoColor=white" alt="Instalar con Obtainium" />
  </a>
  <br /><br />
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium%3A%2F%2Fapp%2F%257B%2522id%2522%253A%2522ar.carpincho.tvlauncher%2522%252C%2522url%2522%253A%2522https%253A%252F%252Fgithub.com%252Fkeze87%252Flean-androidtv-launcher%2522%252C%2522author%2522%253A%2522keze87%2522%252C%2522name%2522%253A%2522Carpincho%2520TV%2520Launcher%2522%252C%2522additionalSettings%2522%253A%2522%257B%255C%2522includePrereleases%255C%2522%253Atrue%257D%2522%257D">
    <img src="docs/obtainium-qr.png" alt="QR para agregar Carpincho TV Launcher en Obtainium" width="220" />
  </a>
</p>

> Escaneá el QR con tu cámara o tocá el botón para agregar **Carpincho TV Launcher** a **Obtainium**.

### Android TV — Downloader by AFTVnews

Si instalás directo desde la TV con **Downloader by AFTVnews**, abrí la app e ingresá el código:

**`8258633`** *(o entrá a `https://github.com/keze87/lean-androidtv-launcher/releases`)*

Elegí el último `.apk` para descargarlo e instalarlo con el control remoto (D-Pad).

## 🚀 Compilación e instalación

```bash
# Ejecutar tests unitarios
./gradlew testDebugUnitTest

# Compilar APK debug
./gradlew assembleDebug

# Desplegar por ADB
./deploy.sh
```

## 🤖 Metodología de desarrollo

El código de este proyecto fue generado con asistencia de inteligencia artificial, bajo dirección humana continua en arquitectura, diseño de producto y revisión técnica. No se trata de generación sin control.

## 📜 Atribuciones y Licencias de Terceros

Este proyecto se distribuye bajo licencia [MIT](LICENSE) e incluye **Gradle Wrapper** (`gradle/wrapper/gradle-wrapper.jar`) bajo licencia **Apache-2.0**, además de dependencias AndroidX / Jetpack Compose (**Apache-2.0**).
