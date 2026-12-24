# PaMpA-TV — Compilación en GitHub Actions (APK Universal)

Proyecto Android **Kotlin + Jetpack Compose TV + Media3 ExoPlayer + LibVLC + Room + WorkManager** listo para compilar **únicamente mediante GitHub Actions** (no requiere Android Studio ni Google Play Services).

## Qué incluye este APK universal
- Compatibilidad: Android 9 (API 28) hasta Android 15 (API 35+).
- Arquitecturas: `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64` (TV Box genéricos, Google TV, Xiaomi TV Box, Chromecast con Google TV, Smart TV Android, AOSP, tablets y móviles).
- Launcher dual: móvil/tablet y **Leanback** (Android TV / Google TV) con banner oficial **PaMpA-TV**.
- Motores híbridos: **Media3 ExoPlayer** (principal) + **LibVLC 3.7.8** (alternativo con cambio automático y manual).
- Control remoto completo: flechas DPAD, OK, Atrás, `CH+`, `CH-`, volumen y acceso rápido a Favoritos.

## Pasos para compilar el APK en GitHub

1. Crea un repositorio nuevo en **GitHub** y sube todo el contenido de este ZIP en la raíz.
2. En GitHub, ve a **Settings → Secrets and variables → Actions → New repository secret**:
   - Nombre: `PAMPA_ADMIN_PASSWORD`
   - Valor: tu clave de administrador para el panel de carga de listas (por ejemplo la clave que elegiste).
   *(El workflow convierte la clave a hash SHA-256 con sal en tiempo de compilación; nunca queda en texto plano en el código.)*
3. *(Opcional para APK Release firmado)* Agrega también los secretos `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` y `KEY_PASSWORD`.
4. Ve a la pestaña **Actions → Compilar PaMpA-TV APK Universal → Run workflow**.
5. Al finalizar, descarga el artefacto **`PaMpA-TV-Universal-Debug-APK`** e instálalo en tu Android TV, TV Box, tablet o teléfono móvil.

## Métodos de carga de listas (Panel Admin protegido)
- Archivo local: `.m3u`, `.m3u8`, `.txt`, `.xml` (XMLTV) y `.zip`.
- URL HTTP/HTTPS con actualización automática (WorkManager).
- Xtream Codes (URL, puerto personalizado, usuario, contraseña, Live/VOD/Series/EPG).
- Conexión directa `IP:PUERTO` (HTTP, HTTPS, MPEG-TS, HLS, DASH, RTSP).
