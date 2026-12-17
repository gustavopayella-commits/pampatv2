# PampaTV independiente para Android

Proyecto React convertido a aplicación Android mediante Capacitor. No utiliza Caffeine, Internet Computer, Motoko ni un VPS. Las listas, favoritos y ajustes se guardan localmente en el dispositivo de cada usuario.

## Generar APK con GitHub Actions

1. Subí todo el contenido de este repositorio a GitHub (rama `main` o `master`).
2. Abrí la pestaña **Actions**.
3. Ejecutá **PampaTV Android APK** con **Run workflow**, o hacé un push a la rama principal.
4. Al finalizar, abrí la ejecución y descargá el artefacto **PampaTV-APK**.
5. Dentro del ZIP del artefacto estará `app-debug.apk`, listo para instalar en Android.

Este workflow genera únicamente APK de depuración instalable. No genera AAB ni publica en GitHub Pages.

## Arquitectura

- React + Vite + Capacitor Android.
- Almacenamiento local en el dispositivo.
- Listas M3U/M3U8 y Xtream Codes desde la interfaz.
- HLS.js para reproducción HLS.
- Cada instalación conserva sus propios datos locales.

## Consideraciones

Las listas remotas, EPG y servidores Xtream pueden requerir que el proveedor permita solicitudes desde el dispositivo. La compatibilidad depende del formato y de las restricciones del proveedor. El proyecto no incluye ni distribuye listas o señales de terceros.
