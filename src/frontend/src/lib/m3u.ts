import type { ParsedChannel } from "@/backend";

/**
 * Parser M3U/M3U8 del lado del navegador. Convierte el texto de una lista en
 * canales listos para enviar al backend. No guarda nada: solo valida y parsea.
 */

export type M3uParseResult =
  | { ok: true; channels: ParsedChannel[] }
  | { ok: false; reason: "invalidHeader" | "empty" | "invalidEntry" };

const ATTR_PATTERN = /([\w-]+)="([^"]*)"/g;

function parseAttributes(line: string): Record<string, string> {
  const attributes: Record<string, string> = {};
  for (const match of line.matchAll(ATTR_PATTERN)) {
    attributes[match[1].toLowerCase()] = match[2];
  }
  return attributes;
}

/** Deriva un nombre de lista a partir del nombre del archivo, sin extensión. */
export function defaultListName(fileName: string): string {
  const base = fileName.split(/[\\/]/).pop() ?? fileName;
  const withoutExtension = base.replace(/\.(m3u8?|txt)$/i, "");
  const cleaned = withoutExtension.replace(/[_-]+/g, " ").trim();
  return cleaned.length > 0 ? cleaned : "Lista M3U";
}

/** Parsea el contenido de un archivo M3U/M3U8 en canales. */
export function parseM3u(content: string): M3uParseResult {
  const lines = content
    .replace(/^\uFEFF/, "")
    .split(/\r?\n/)
    .map((line) => line.trim());

  const hasHeader = lines.some((line) => line.startsWith("#EXTM3U"));
  if (!hasHeader) return { ok: false, reason: "invalidHeader" };

  const channels: ParsedChannel[] = [];
  let pending: {
    name: string;
    tvgId: string;
    logo: string;
    groupTitle: string;
    userAgent?: string;
    referrer?: string;
  } | null = null;

  for (const line of lines) {
    if (line.length === 0) continue;

    if (line.startsWith("#EXTINF:")) {
      const commaIndex = line.indexOf(",");
      const meta = commaIndex >= 0 ? line.slice(0, commaIndex) : line;
      const name = commaIndex >= 0 ? line.slice(commaIndex + 1).trim() : "";
      const attributes = parseAttributes(meta);
      pending = {
        name,
        tvgId: attributes["tvg-id"] ?? "",
        logo: attributes["tvg-logo"] ?? "",
        groupTitle: attributes["group-title"] ?? "",
      };
      continue;
    }

    if (line.startsWith("#EXTVLCOPT:") && pending) {
      const option = line.slice("#EXTVLCOPT:".length);
      const separator = option.indexOf("=");
      if (separator > 0) {
        const key = option.slice(0, separator).trim().toLowerCase();
        const value = option.slice(separator + 1).trim();
        if (key === "http-user-agent") pending.userAgent = value;
        if (key === "http-referrer") pending.referrer = value;
      }
      continue;
    }

    if (line.startsWith("#")) continue;

    // Línea de URL: cierra la entrada pendiente.
    if (pending) {
      if (pending.name.length === 0 || line.length === 0) {
        return { ok: false, reason: "invalidEntry" };
      }
      channels.push({
        name: pending.name,
        tvgId: pending.tvgId,
        logo: pending.logo,
        groupTitle: pending.groupTitle,
        url: line,
        userAgent: pending.userAgent,
        referrer: pending.referrer,
      });
      pending = null;
    }
  }

  if (channels.length === 0) return { ok: false, reason: "empty" };
  return { ok: true, channels };
}
