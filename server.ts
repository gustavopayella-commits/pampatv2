import express, { NextFunction, Request, Response } from 'express';
import path from 'path';
import fs from 'fs';
import net from 'net';
import crypto from 'crypto';
import dns from 'dns/promises';
import JSZip from 'jszip';
import { createServer as createViteServer } from 'vite';
import { fileURLToPath } from 'url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const PORT = Number(process.env.PORT) || 3000;
const ANDROID_DIR = path.resolve(__dirname, 'android');
const USER_LOGO_FILE = path.resolve(__dirname, 'public/assets/aistudio/pampatv_logo_6197ced0.png');
const SESSION_TTL_MS = 12 * 60 * 60 * 1000;

// Fixed immutable password hash (salted scrypt — never modifiable via API or UI)
const FIXED_PANEL_SALT = 'bea3e0fa043a789dcfbb20fe9370b4f5';
const FIXED_PANEL_HASH =
  '4053c5e3e6eaa84e74a0cd86eac724cfb4d984642f76659001c244c6872cde2296055e795a0617af7ce52305866fb4344be4f70f5b25501164edb75cb089ce73';

interface SessionEntry {
  createdAt: number;
  expiresAt: number;
}

const activeSessions = new Map<string, SessionEntry>();
const failedAttempts = new Map<string, { count: number; lockUntil: number }>();

function safeEqualHex(a: string, b: string): boolean {
  const bufA = Buffer.from(a, 'hex');
  const bufB = Buffer.from(b, 'hex');
  if (bufA.length !== bufB.length) return false;
  return crypto.timingSafeEqual(bufA, bufB);
}

function verifyPasscode(candidate: string): boolean {
  const derived = crypto.scryptSync(candidate, FIXED_PANEL_SALT, 64).toString('hex');
  return safeEqualHex(derived, FIXED_PANEL_HASH);
}

function extractBearerToken(req: Request): string | null {
  const header = req.headers.authorization || '';
  if (!header.startsWith('Bearer ')) return null;
  return header.slice(7).trim() || null;
}

function isTokenValid(token: string | null): boolean {
  if (!token) return false;
  const entry = activeSessions.get(token);
  if (!entry) return false;
  if (Date.now() > entry.expiresAt) {
    activeSessions.delete(token);
    return false;
  }
  return true;
}

function issueSessionToken(): string {
  const token = crypto.randomBytes(32).toString('base64url');
  const now = Date.now();
  activeSessions.set(token, { createdAt: now, expiresAt: now + SESSION_TTL_MS });
  return token;
}

function requirePanelAuth(req: Request, res: Response, next: NextFunction): void {
  const token = extractBearerToken(req);
  if (!isTokenValid(token)) {
    res.status(401).json({ error: 'Desbloquea el panel Listas IPTV con tu contraseña para continuar.' });
    return;
  }
  next();
}

function getClientKey(req: Request): string {
  return req.ip || req.socket.remoteAddress || 'unknown';
}

/**
 * Checks if an IPv4/IPv6 address is loopback, private, link-local, or cloud metadata.
 */
function isBlockedIp(ip: string): boolean {
  const normalized = ip.toLowerCase();
  if (normalized === '::1' || normalized === '0.0.0.0' || normalized.startsWith('fe80:')) {
    return true;
  }
  if (normalized.startsWith('fc') || normalized.startsWith('fd')) {
    return true;
  }
  const v4 = normalized.startsWith('::ffff:') ? normalized.slice(7) : normalized;
  if (net.isIPv4(v4)) {
    const parts = v4.split('.').map(Number);
    const [a, b] = parts;
    if (a === 127) return true;
    if (a === 10) return true;
    if (a === 172 && b >= 16 && b <= 31) return true;
    if (a === 192 && b === 168) return true;
    if (a === 169 && b === 254) return true;
    if (a === 0) return true;
  }
  return false;
}

async function validateExternalUrl(rawUrl: string): Promise<URL> {
  const parsed = new URL(rawUrl);
  if (parsed.protocol !== 'http:' && parsed.protocol !== 'https:') {
    throw new Error('Solo se permiten URLs HTTP o HTTPS.');
  }
  const host = parsed.hostname.toLowerCase();
  if (host === 'localhost' || host.endsWith('.local')) {
    throw new Error('Direcciones locales bloqueadas por seguridad en el proxy del servidor.');
  }
  if (net.isIP(host)) {
    if (isBlockedIp(host)) {
      throw new Error('Dirección IP privada o de bucle invertido bloqueada por seguridad.');
    }
    return parsed;
  }
  try {
    const lookup = await dns.lookup(host, { all: true });
    for (const addr of lookup) {
      if (isBlockedIp(addr.address)) {
        throw new Error('El destino resuelve a una dirección interna no permitida.');
      }
    }
  } catch (err) {
    if (err instanceof Error && err.message.includes('interna')) throw err;
  }
  return parsed;
}

function walkDir(baseDir: string, currentDir = baseDir): { path: string; size: number }[] {
  if (!fs.existsSync(currentDir)) return [];
  const out: { path: string; size: number }[] = [];
  const entries = fs.readdirSync(currentDir, { withFileTypes: true });
  for (const entry of entries) {
    const fullPath = path.join(currentDir, entry.name);
    if (entry.isDirectory()) {
      out.push(...walkDir(baseDir, fullPath));
    } else if (entry.isFile()) {
      const stat = fs.statSync(fullPath);
      out.push({
        path: path.relative(baseDir, fullPath).replace(/\\/g, '/'),
        size: stat.size,
      });
    }
  }
  return out.sort((a, b) => a.path.localeCompare(b.path));
}

async function startServer() {
  const app = express();
  app.use(express.json({ limit: '1mb' }));

  app.get('/api/health', (_req: Request, res: Response) => {
    res.json({ ok: true, app: 'PaMpATv' });
  });

  /**
   * Playlist Panel Auth Routes (permanent immutable password hash)
   */
  app.get('/api/panel-auth/status', (req: Request, res: Response) => {
    res.json({
      configured: true,
      immutable: true,
      unlocked: isTokenValid(extractBearerToken(req)),
    });
  });

  app.post('/api/panel-auth/setup', (_req: Request, res: Response) => {
    res.status(403).json({ error: 'La contraseña es fija y no se puede modificar.' });
  });

  app.post('/api/panel-auth/unlock', (req: Request, res: Response) => {
    const key = getClientKey(req);
    const attempt = failedAttempts.get(key);
    if (attempt && Date.now() < attempt.lockUntil) {
      const waitSec = Math.ceil((attempt.lockUntil - Date.now()) / 1000);
      res.status(429).json({ error: `Demasiados intentos. Espera ${waitSec} s antes de volver a probar.` });
      return;
    }

    const password = typeof req.body?.password === 'string' ? req.body.password : '';
    if (!password) {
      res.status(400).json({ error: 'Ingresa la contraseña del panel.' });
      return;
    }

    if (!verifyPasscode(password)) {
      const nextCount = (attempt?.count || 0) + 1;
      failedAttempts.set(key, {
        count: nextCount,
        lockUntil: nextCount >= 5 ? Date.now() + 10_000 : 0,
      });
      res.status(401).json({ error: 'Contraseña incorrecta.' });
      return;
    }

    failedAttempts.delete(key);
    const token = issueSessionToken();
    res.json({ ok: true, token, immutable: true });
  });

  app.post('/api/panel-auth/change', (_req: Request, res: Response) => {
    res.status(403).json({ error: 'La contraseña es fija y no se puede cambiar.' });
  });

  app.post('/api/panel-auth/lock', (req: Request, res: Response) => {
    const token = extractBearerToken(req);
    if (token) activeSessions.delete(token);
    res.json({ ok: true });
  });

  /**
   * Protected proxy to load external M3U/M3U8/TXT/XMLTV playlists without browser CORS issues.
   */
  app.get('/api/proxy', requirePanelAuth, async (req: Request, res: Response) => {
    const rawUrl = String(req.query.url ?? '').trim();
    if (!rawUrl) {
      res.status(400).json({ error: 'Falta el parámetro url.' });
      return;
    }

    let safeUrl: URL;
    try {
      safeUrl = await validateExternalUrl(rawUrl);
    } catch (err) {
      res.status(400).json({ error: err instanceof Error ? err.message : 'URL inválida.' });
      return;
    }

    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 15000);
    try {
      const upstream = await fetch(safeUrl.toString(), {
        signal: controller.signal,
        headers: {
          'User-Agent': 'PaMpATv/1.0 (Universal IPTV Client)',
          Accept: '*/*',
        },
        redirect: 'manual',
      });

      if (upstream.status >= 300 && upstream.status < 400) {
        const location = upstream.headers.get('location');
        if (!location) {
          res.status(502).json({ error: 'Redirección remota sin destino.' });
          return;
        }
        const redirectedUrl = await validateExternalUrl(new URL(location, safeUrl).toString());
        const second = await fetch(redirectedUrl.toString(), {
          signal: controller.signal,
          headers: { 'User-Agent': 'PaMpATv/1.0' },
        });
        if (!second.ok) {
          res.status(second.status).json({ error: `El servidor respondió HTTP ${second.status}` });
          return;
        }
        const text = await second.text();
        res.setHeader('Content-Type', 'text/plain; charset=utf-8');
        res.send(text);
        return;
      }

      if (!upstream.ok) {
        res.status(upstream.status).json({ error: `El servidor respondió HTTP ${upstream.status}` });
        return;
      }

      const contentLength = Number(upstream.headers.get('content-length') || 0);
      if (contentLength > 20 * 1024 * 1024) {
        res.status(413).json({ error: 'La lista excede el límite de 20 MB.' });
        return;
      }

      const text = await upstream.text();
      res.setHeader('Content-Type', 'text/plain; charset=utf-8');
      res.send(text);
    } catch (err) {
      res.status(502).json({
        error: err instanceof Error ? err.message : 'No se pudo conectar con la URL remota.',
      });
    } finally {
      clearTimeout(timer);
    }
  });

  /**
   * Protected Xtream Codes API relay (server_url, port, username, password).
   */
  app.post('/api/xtream', requirePanelAuth, async (req: Request, res: Response) => {
    const { serverUrl, port, username, password } = req.body ?? {};
    if (!serverUrl || !username || !password) {
      res.status(400).json({ error: 'Completa servidor, usuario y contraseña.' });
      return;
    }

    const rawHost = String(serverUrl).trim().replace(/\/+$/, '');
    const withScheme = /^https?:\/\//i.test(rawHost) ? rawHost : `http://${rawHost}`;

    let baseUrl: URL;
    try {
      const parsed = new URL(withScheme);
      const validPort = Number(port);
      if (Number.isInteger(validPort) && validPort > 0 && validPort <= 65535) {
        parsed.port = String(validPort);
      }
      baseUrl = await validateExternalUrl(parsed.toString());
    } catch (err) {
      res.status(400).json({ error: err instanceof Error ? err.message : 'Servidor inválido.' });
      return;
    }

    const u = encodeURIComponent(String(username));
    const p = encodeURIComponent(String(password));
    const origin = `${baseUrl.protocol}//${baseUrl.host}`;

    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 15000);
    try {
      const authResp = await fetch(`${origin}/player_api.php?username=${u}&password=${p}`, {
        signal: controller.signal,
      });
      if (!authResp.ok) {
        res.status(authResp.status).json({ error: `Servidor Xtream respondió HTTP ${authResp.status}` });
        return;
      }
      const authData = await authResp.json();
      if (!authData?.user_info || String(authData.user_info.auth) === '0') {
        res.status(401).json({ error: 'Credenciales Xtream Codes rechazadas por el servidor.' });
        return;
      }

      const [liveResp, vodResp, seriesResp] = await Promise.all([
        fetch(`${origin}/player_api.php?username=${u}&password=${p}&action=get_live_streams`, { signal: controller.signal }),
        fetch(`${origin}/player_api.php?username=${u}&password=${p}&action=get_vod_streams`, { signal: controller.signal }),
        fetch(`${origin}/player_api.php?username=${u}&password=${p}&action=get_series`, { signal: controller.signal }),
      ]);

      const live = liveResp.ok ? await liveResp.json() : [];
      const vod = vodResp.ok ? await vodResp.json() : [];
      const series = seriesResp.ok ? await seriesResp.json() : [];

      res.json({
        origin,
        userInfo: authData.user_info,
        epgUrl: `${origin}/xmltv.php?username=${u}&password=${p}`,
        live: Array.isArray(live) ? live : [],
        vod: Array.isArray(vod) ? vod : [],
        series: Array.isArray(series) ? series : [],
      });
    } catch (err) {
      res.status(502).json({
        error: err instanceof Error ? err.message : 'Error al consultar servidor Xtream Codes.',
      });
    } finally {
      clearTimeout(timer);
    }
  });

  app.get('/api/android-files', (_req: Request, res: Response) => {
    const files = walkDir(ANDROID_DIR);
    res.json({ root: 'PaMpATv', files });
  });

  app.get('/api/android-file', (req: Request, res: Response) => {
    const rel = String(req.query.path ?? '').trim();
    if (!rel) {
      res.status(400).json({ error: 'Falta el parámetro path.' });
      return;
    }
    const resolved = path.resolve(ANDROID_DIR, rel);
    if (!resolved.startsWith(ANDROID_DIR + path.sep) || !fs.existsSync(resolved)) {
      res.status(404).json({ error: 'Archivo no encontrado.' });
      return;
    }
    if (fs.statSync(resolved).isDirectory()) {
      res.status(400).json({ error: 'La ruta solicitada es un directorio.' });
      return;
    }
    const content = fs.readFileSync(resolved, 'utf8');
    res.setHeader('Content-Type', 'text/plain; charset=utf-8');
    res.send(content);
  });

  /**
   * Streams a GitHub-ready PaMpATv.zip (never includes local .pampatv-auth secrets).
   */
  app.get('/api/download/pampatv-zip', async (req: Request, res: Response) => {
    try {
      const includeWeb = String(req.query.includeWeb ?? '1') !== '0';
      const zip = new JSZip();

      const addDirToZip = (diskDir: string, zipPrefix: string) => {
        if (!fs.existsSync(diskDir)) return;
        const entries = fs.readdirSync(diskDir, { withFileTypes: true });
        for (const entry of entries) {
          if (entry.name === '.pampatv-auth' || entry.name === 'node_modules' || entry.name === 'dist') {
            continue;
          }
          const full = path.join(diskDir, entry.name);
          const rel = `${zipPrefix}/${entry.name}`;
          if (entry.isDirectory()) {
            addDirToZip(full, rel);
          } else if (entry.isFile()) {
            zip.file(rel, fs.readFileSync(full));
          }
        }
      };

      // Android project is rooted cleanly so uploading android-project/ to GitHub builds directly!
      if (includeWeb) {
        addDirToZip(ANDROID_DIR, 'PaMpATv/android-project');
      } else {
        addDirToZip(ANDROID_DIR, 'PaMpATv');
      }

      if (fs.existsSync(USER_LOGO_FILE)) {
        const target = includeWeb ? 'PaMpATv/assets/pampatv_logo.png' : 'PaMpATv/assets/pampatv_logo.png';
        zip.file(target, fs.readFileSync(USER_LOGO_FILE));
      }

      if (includeWeb) {
        const webEntries = [
          'src',
          'public',
          '.github',
          'index.html',
          'package.json',
          'tsconfig.json',
          'vite.config.ts',
          'server.ts',
          'metadata.json',
          '.env.example',
          '.gitignore',
        ];
        for (const entry of webEntries) {
          const full = path.resolve(__dirname, entry);
          if (!fs.existsSync(full)) continue;
          const stat = fs.statSync(full);
          if (stat.isDirectory()) {
            addDirToZip(full, `PaMpATv/web-app/${entry}`);
          } else {
            zip.file(`PaMpATv/web-app/${entry}`, fs.readFileSync(full));
          }
        }
      }

      const readmeTarget = includeWeb ? 'PaMpATv/LEEME.md' : 'PaMpATv/LEEME.md';
      zip.file(
        readmeTarget,
        `# PaMpATv — Proyecto Universal IPTV (GitHub Build Ready)\n\n` +
          `- Sin listas de canales precargadas: el usuario agrega sus propias fuentes desde el panel protegido con contraseña (**Listas IPTV**).\n` +
          `- Incluye el logo oficial **PaMpATv**.\n` +
          `- Compatible con **GitHub Actions** para compilar APKs Android (Debug y Release opcional) automáticamente.\n\n` +
          `## Compilar APK en GitHub\n` +
          `1. Crea un repositorio en GitHub y sube los archivos de \`android-project/\` (si usas el ZIP solo Android, sube directamente la raíz de \`PaMpATv/\`).\n` +
          `2. Ve a la pestaña **Actions** y espera a que finalice **PaMpATv Android APK Build**.\n` +
          `3. Descarga **PaMpATv-Debug-APKs** (incluye APK universal ARM64 + ARMv7 + x86 + x86_64).\n` +
          `4. Opcional: ejecuta el workflow manualmente con \`build_release=true\` para generar también los APKs Release.\n`
      );

      const buffer = await zip.generateAsync({
        type: 'nodebuffer',
        compression: 'DEFLATE',
        compressionOptions: { level: 6 },
      });

      const fileName = includeWeb ? 'PaMpATv.zip' : 'PaMpATv-Android.zip';
      res.setHeader('Content-Type', 'application/zip');
      res.setHeader('Content-Disposition', `attachment; filename="${fileName}"`);
      res.setHeader('Content-Length', String(buffer.length));
      res.send(buffer);
    } catch (err) {
      res.status(500).json({
        error: err instanceof Error ? err.message : 'No se pudo generar el archivo ZIP.',
      });
    }
  });

  if (process.env.NODE_ENV === 'production') {
    const distPath = path.resolve(__dirname, 'dist');
    app.use(express.static(distPath));
    app.get('*', (_req: Request, res: Response) => {
      res.sendFile(path.join(distPath, 'index.html'));
    });
  } else {
    const vite = await createViteServer({
      server: { middlewareMode: true },
      appType: 'spa',
    });
    app.use(vite.middlewares);
  }

  app.listen(PORT, '0.0.0.0', () => {
    console.log(`PaMpATv running on http://localhost:${PORT}`);
  });
}

startServer().catch((err) => {
  console.error('Failed to start PaMpATv server:', err);
  process.exit(1);
});
