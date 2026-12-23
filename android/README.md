# PaMpATv — Proyecto Android TV & Móvil (Kotlin + Jetpack Compose)

Aplicación IPTV universal preparada para GitHub Actions, Android TV, Google TV, TV Box AOSP (sin depender de Google Play Services), tablets y teléfonos Android 9–15 (API 28–35).

## Especificaciones técnicas
- **Min SDK**: Android 9 (API 28)
- **Target SDK**: Android 15 (API 35)
- **Arquitecturas**: `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64` + APK Universal
- **Interfaz**: Jetpack Compose + Material Design 3 + Compose for TV (Leanback)
- **Motor Híbrido**: AndroidX Media3 ExoPlayer (principal) + LibVLC 3.6.0 (alternativo automático)
- **Base de datos**: Room Offline (listas, canales, favoritos, historial y EPG XMLTV)
- **Red**: Retrofit + OkHttp (M3U/M3U8, TXT, ZIP, URL, Xtream Codes, IP:PUERTO)
- **Sincronización**: WorkManager periódico

## Compilar APK automáticamente en GitHub
1. Sube esta carpeta como raíz de un repositorio de GitHub.
2. GitHub Actions ejecutará `.github/workflows/android-build.yml`.
3. Descarga `PaMpATv-Debug-APKs` (o lanza manualmente con `build_release=true`) desde la pestaña **Actions**.
