# PampaTV independiente

PampaTV es una aplicación web estática: no usa Caffeine, Internet Computer, canisters, backend central ni VPS.

## Datos por usuario

Cada persona administra sus propias listas desde su navegador/dispositivo. Los datos se guardan localmente en el navegador y no se comparten ni sincronizan entre usuarios o dispositivos. Si se borran los datos del sitio o del navegador, las listas guardadas pueden perderse.

## Fuentes compatibles

- **Archivo M3U/M3U8:** se procesa localmente; recomendado para evitar restricciones CORS.
- **URL M3U y guía XMLTV:** el servidor de origen debe permitir solicitudes desde el dominio de PampaTV mediante CORS.
- **Xtream Codes:** el servidor del proveedor debe permitir solicitudes desde el navegador mediante CORS. Las credenciales se almacenan localmente en el dispositivo.

Una web estática no puede actuar como proxy para proveedores que bloquean CORS. En esos casos se necesita que el proveedor habilite CORS o un proxy externo, que este proyecto no incluye.

## Desarrollo local

```bash
cd src/frontend
npm install
npm run dev
npm run build
```

## Publicar gratis en GitHub Pages

1. Subí el repositorio a GitHub en la rama `main`.
2. En **Settings → Pages**, seleccioná **GitHub Actions** como fuente.
3. Hacé push a `main`; el workflow `.github/workflows/deploy-pages.yml` compila y publica `src/frontend/dist`.