import type {
  BufferSettings,
  Channel,
  ContentKind,
  DirectStreamConfig,
  EpgProgram,
  StreamFormat,
  XtreamCredentials,
} from '../types/iptv';

/**
 * Detects the IPTV stream format, protocol, and whether it uses a raw IP:PORT endpoint.
 */
export function detectStreamFormat(rawUrl: string): {
  format: StreamFormat;
  protocol: string;
  isDirectIp: boolean;
} {
  const trimmed = rawUrl.trim();
  const lower = trimmed.toLowerCase();

  let protocol = 'unknown';
  let host = '';
  try {
    const parsed = new URL(trimmed);
    protocol = parsed.protocol.replace(':', '');
    host = parsed.hostname;
  } catch {
    if (lower.startsWith('rtsp://')) protocol = 'rtsp';
    else if (lower.startsWith('https://')) protocol = 'https';
    else if (lower.startsWith('http://')) protocol = 'http';
  }

  const isDirectIp = /^(\d{1,3}\.){3}\d{1,3}$/.test(host) || /^\[[0-9a-f:]+\]$/i.test(host);

  let format: StreamFormat = 'unknown';
  const cleanPath = lower.split('?')[0].split('#')[0];

  if (protocol === 'rtsp' || cleanPath.endsWith('.sdp')) {
    format = 'rtsp';
  } else if (cleanPath.endsWith('.m3u8') || cleanPath.includes('/hls/') || lower.includes('output=m3u8') || lower.includes('output=hls')) {
    format = 'hls';
  } else if (cleanPath.endsWith('.mpd') || cleanPath.includes('/dash/')) {
    format = 'dash';
  } else if (cleanPath.endsWith('.ts') || cleanPath.endsWith('.m2ts') || lower.includes('output=ts') || lower.includes('output=mpegts')) {
    format = 'mpegts';
  } else if (cleanPath.endsWith('.mp4') || cleanPath.endsWith('.m4v')) {
    format = 'mp4';
  } else if (cleanPath.endsWith('.mkv')) {
    format = 'mkv';
  } else if (cleanPath.endsWith('.webm')) {
    format = 'webm';
  } else if (protocol === 'http' || protocol === 'https') {
    format = isDirectIp ? 'mpegts' : 'hls';
  }

  return { format, protocol, isDirectIp };
}

/**
 * Classifies a channel into standard Spanish IPTV categories when group-title is missing or vague.
 */
export function autoCategorizeChannel(name: string, rawGroup?: string, url?: string): {
  group: string;
  kind: ContentKind;
} {
  const g = (rawGroup ?? '').trim();
  const haystack = `${g} ${name} ${url ?? ''}`.toLowerCase();

  let kind: ContentKind = 'live';
  if (
    haystack.includes('/movie/') ||
    /\b(pel[ií]cula|movie|vod|cinema|cine|film)\b/.test(haystack)
  ) {
    kind = 'movie';
  } else if (
    haystack.includes('/series/') ||
    /\b(serie|series|temporada|season|s\d{1,2}e\d{1,2}|episodio)\b/.test(haystack)
  ) {
    kind = 'series';
  }

  if (g && !['undefined', 'uncategorized', 'general', 'sin categoría', 'other', 'otro'].includes(g.toLowerCase())) {
    return { group: g, kind };
  }

  if (/sport|deport|f[uú]tbol|football|soccer|tennis|nba|f1|boxeo|espn|tyc|fox sport|dazn|stadium/.test(haystack)) {
    return { group: 'Deportes', kind: 'live' };
  }
  if (/news|noticia|info|cnn|bbc|c5n|tn\b|24h|euronews|reuters/.test(haystack)) {
    return { group: 'Noticias', kind: 'live' };
  }
  if (kind === 'movie' || /cine|movie|film|hbo|paramount|pel[ií]cula/.test(haystack)) {
    return { group: 'Películas', kind: kind === 'live' ? 'movie' : kind };
  }
  if (kind === 'series' || /serie|drama|novela|netflix|sitcom/.test(haystack)) {
    return { group: 'Series', kind: kind === 'live' ? 'series' : kind };
  }
  if (/docu|natgeo|discovery|history|ciencia|cosmos|planet/.test(haystack)) {
    return { group: 'Documentales', kind: 'live' };
  }
  if (/m[uú]sic|music|mtv|radio|concert|rock|jazz|pop|viva/.test(haystack)) {
    return { group: 'Música', kind: 'live' };
  }
  if (/kids|infantil|cartoon|disney|nick|anime|niñ/.test(haystack)) {
    return { group: 'Infantil', kind: 'live' };
  }
  if (/argentina|espa[ñn]a|m[eé]xico|colombia|chile|uruguay|per[uú]|usa|brasil|latam/.test(haystack)) {
    return { group: 'Países', kind };
  }
  return { group: 'Entretenimiento', kind };
}

function extractAttr(extinfLine: string, attrName: string): string | undefined {
  const regex = new RegExp(`${attrName}\\s*=\\s*"([^"]*)"`, 'i');
  const match = extinfLine.match(regex);
  return match?.[1]?.trim() || undefined;
}

function hashShortId(str: string): string {
  let h = 2166136261;
  for (let i = 0; i < str.length; i++) {
    h ^= str.charCodeAt(i);
    h = Math.imul(h, 16777619);
  }
  return (h >>> 0).toString(36);
}

/**
 * Parses M3U, M3U8, or plain TXT IPTV playlists into structured Channel objects.
 */
export function parseM3U(content: string, playlistId: string, startNumber = 1): Channel[] {
  const lines = content.replace(/\r\n/g, '\n').replace(/\r/g, '\n').split('\n');
  const channels: Channel[] = [];

  let pendingName = '';
  let pendingLogo: string | undefined;
  let pendingGroup: string | undefined;
  let pendingTvgId: string | undefined;
  let pendingTvgName: string | undefined;
  let pendingCountry: string | undefined;
  let pendingUserAgent: string | undefined;
  let pendingReferrer: string | undefined;

  const isUrlLine = (line: string): boolean => /^(https?|rtsp):\/\/\S+/i.test(line);

  for (const rawLine of lines) {
    const line = rawLine.trim();
    if (!line) continue;

    if (line.toUpperCase().startsWith('#EXTINF')) {
      pendingTvgId = extractAttr(line, 'tvg-id');
      pendingTvgName = extractAttr(line, 'tvg-name');
      pendingLogo = extractAttr(line, 'tvg-logo');
      pendingGroup = extractAttr(line, 'group-title');
      pendingCountry = extractAttr(line, 'tvg-country');
      const commaIdx = line.lastIndexOf(',');
      pendingName = commaIdx !== -1 ? line.slice(commaIdx + 1).trim() : pendingTvgName || '';
      continue;
    }

    if (line.toUpperCase().startsWith('#EXTVLCOPT:')) {
      const opt = line.slice('#EXTVLCOPT:'.length).trim();
      if (opt.toLowerCase().startsWith('http-user-agent=')) {
        pendingUserAgent = opt.slice('http-user-agent='.length).trim();
      } else if (opt.toLowerCase().startsWith('http-referrer=')) {
        pendingReferrer = opt.slice('http-referrer='.length).trim();
      }
      continue;
    }

    if (line.startsWith('#')) {
      continue;
    }

    // Handle TXT lines like "Canal Nombre, http://..." or "Canal Nombre | http://..."
    let url = line;
    let inlineName = '';
    if (!isUrlLine(line)) {
      const match = line.match(/^(.+?)\s*[,|;]\s*((?:https?|rtsp):\/\/\S+)/i);
      if (!match) continue;
      inlineName = match[1].trim();
      url = match[2].trim();
    }

    const { format, protocol, isDirectIp } = detectStreamFormat(url);
    const num = startNumber + channels.length;
    const finalName = pendingName || inlineName || pendingTvgName || `Canal ${num}`;
    const { group, kind } = autoCategorizeChannel(finalName, pendingGroup, url);

    channels.push({
      id: `${playlistId}-${hashShortId(`${url}|${finalName}|${num}`)}`,
      name: finalName,
      url,
      logo: pendingLogo && /^https?:\/\//i.test(pendingLogo) ? pendingLogo : undefined,
      group,
      country: pendingCountry,
      kind,
      tvgId: pendingTvgId,
      tvgName: pendingTvgName,
      playlistId,
      format,
      protocol,
      isDirectIp,
      number: num,
      userAgent: pendingUserAgent,
      referrer: pendingReferrer,
    });

    pendingName = '';
    pendingLogo = undefined;
    pendingGroup = undefined;
    pendingTvgId = undefined;
    pendingTvgName = undefined;
    pendingCountry = undefined;
    pendingUserAgent = undefined;
    pendingReferrer = undefined;
  }

  return channels;
}

/**
 * Parses XMLTV timestamp (e.g. "20261222183000 +0000" or "20261222183000") to epoch milliseconds.
 */
export function parseXmltvTimestamp(raw: string): number {
  const match = raw.trim().match(/^(\d{4})(\d{2})(\d{2})(\d{2})(\d{2})(\d{2})(?:\s*([+-]\d{2})(\d{2}))?/);
  if (!match) return 0;
  const [, y, mo, d, h, mi, s, tzH, tzM] = match;
  const baseUtc = Date.UTC(
    Number(y),
    Number(mo) - 1,
    Number(d),
    Number(h),
    Number(mi),
    Number(s)
  );
  if (!tzH || !tzM) return baseUtc;
  const sign = tzH.startsWith('-') ? -1 : 1;
  const offsetMinutes = sign * (Math.abs(Number(tzH)) * 60 + Number(tzM));
  return baseUtc - offsetMinutes * 60_000;
}

function decodeXmlEntities(text: string): string {
  return text
    .replace(/&amp;/g, '&')
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .replace(/&quot;/g, '"')
    .replace(/&apos;/g, "'")
    .trim();
}

/**
 * Pure XMLTV parser compatible with both Node.js and browser runtimes.
 */
export function parseXMLTV(xmlString: string): EpgProgram[] {
  const programs: EpgProgram[] = [];
  const progRegex = /<programme\s+([^>]+)>([\s\S]*?)<\/programme>/gi;
  let match: RegExpExecArray | null;

  while ((match = progRegex.exec(xmlString)) !== null) {
    const attrs = match[1];
    const body = match[2];

    const startRaw = attrs.match(/start\s*=\s*"([^"]+)"/i)?.[1];
    const stopRaw = attrs.match(/stop\s*=\s*"([^"]+)"/i)?.[1];
    const channelId = attrs.match(/channel\s*=\s*"([^"]+)"/i)?.[1];

    if (!startRaw || !stopRaw || !channelId) continue;

    const start = parseXmltvTimestamp(startRaw);
    const stop = parseXmltvTimestamp(stopRaw);
    if (!start || !stop || stop <= start) continue;

    const title = decodeXmlEntities(body.match(/<title[^>]*>([\s\S]*?)<\/title>/i)?.[1] ?? 'Programa sin título');
    const description = decodeXmlEntities(body.match(/<desc[^>]*>([\s\S]*?)<\/desc>/i)?.[1] ?? '');
    const category = decodeXmlEntities(body.match(/<category[^>]*>([\s\S]*?)<\/category>/i)?.[1] ?? 'General');

    programs.push({
      id: `epg-${hashShortId(`${channelId}|${start}|${title}`)}`,
      channelId: channelId.trim(),
      title,
      description,
      category,
      start,
      stop,
    });
  }

  return programs.sort((a, b) => a.start - b.start);
}

/**
 * Associates current and upcoming EPG programs to a given channel by tvg-id or normalized name.
 */
export function matchEpgToChannel(
  channel: Channel,
  programs: EpgProgram[],
  nowMs: number
): { current: EpgProgram | null; upcoming: EpgProgram[] } {
  const norm = (s: string) => s.toLowerCase().replace(/[^a-z0-9]/g, '');
  const targetId = channel.tvgId ? norm(channel.tvgId) : '';
  const targetName = norm(channel.name);

  const matching = programs
    .filter((p) => {
      const pNorm = norm(p.channelId);
      return (targetId && pNorm === targetId) || pNorm === targetName;
    })
    .sort((a, b) => a.start - b.start);

  const current = matching.find((p) => p.start <= nowMs && p.stop > nowMs) ?? null;
  const upcoming = matching.filter((p) => p.start > nowMs).slice(0, 6);
  return { current, upcoming };
}

/**
 * Detects duplicate channels by canonicalized stream URL or identical name + group.
 */
export function findDuplicateChannels(channels: Channel[]): {
  duplicateIds: Set<string>;
  duplicateGroups: { key: string; count: number; sampleName: string }[];
} {
  const urlBuckets = new Map<string, Channel[]>();
  const nameBuckets = new Map<string, Channel[]>();

  for (const ch of channels) {
    const cleanUrl = ch.url.trim().toLowerCase().replace(/\/+$/, '');
    const urlList = urlBuckets.get(cleanUrl) ?? [];
    urlList.push(ch);
    urlBuckets.set(cleanUrl, urlList);

    const nameKey = `${ch.name.trim().toLowerCase()}|${ch.group.trim().toLowerCase()}`;
    const nameList = nameBuckets.get(nameKey) ?? [];
    nameList.push(ch);
    nameBuckets.set(nameKey, nameList);
  }

  const duplicateIds = new Set<string>();
  const duplicateGroups: { key: string; count: number; sampleName: string }[] = [];

  for (const [key, list] of urlBuckets.entries()) {
    if (list.length > 1) {
      list.slice(1).forEach((ch) => duplicateIds.add(ch.id));
      duplicateGroups.push({ key, count: list.length, sampleName: list[0].name });
    }
  }
  for (const [key, list] of nameBuckets.entries()) {
    if (list.length > 1) {
      list.slice(1).forEach((ch) => duplicateIds.add(ch.id));
      if (!duplicateGroups.some((g) => g.sampleName === list[0].name)) {
        duplicateGroups.push({ key, count: list.length, sampleName: list[0].name });
      }
    }
  }

  return { duplicateIds, duplicateGroups };
}

/**
 * Normalizes and constructs Xtream Codes API & EPG URLs safely.
 */
export function buildXtreamUrls(creds: XtreamCredentials): {
  baseUrl: string;
  authUrl: string;
  m3uUrl: string;
  epgUrl: string;
  liveApiUrl: string;
  vodApiUrl: string;
  seriesApiUrl: string;
} {
  const rawHost = creds.serverUrl.trim().replace(/\/+$/, '');
  const withScheme = /^https?:\/\//i.test(rawHost) ? rawHost : `http://${rawHost}`;
  const parsed = new URL(withScheme);
  const validPort = Number.isInteger(creds.port) && creds.port > 0 && creds.port <= 65535;
  const portSegment = validPort ? `:${creds.port}` : parsed.port ? `:${parsed.port}` : '';
  const baseUrl = `${parsed.protocol}//${parsed.hostname}${portSegment}`;

  const u = encodeURIComponent(creds.username.trim());
  const p = encodeURIComponent(creds.password);

  return {
    baseUrl,
    authUrl: `${baseUrl}/player_api.php?username=${u}&password=${p}`,
    m3uUrl: `${baseUrl}/get.php?username=${u}&password=${p}&type=m3u_plus&output=m3u8`,
    epgUrl: `${baseUrl}/xmltv.php?username=${u}&password=${p}`,
    liveApiUrl: `${baseUrl}/player_api.php?username=${u}&password=${p}&action=get_live_streams`,
    vodApiUrl: `${baseUrl}/player_api.php?username=${u}&password=${p}&action=get_vod_streams`,
    seriesApiUrl: `${baseUrl}/player_api.php?username=${u}&password=${p}&action=get_series`,
  };
}

/**
 * Builds a validated direct IP:PORT stream URL.
 */
export function buildDirectStreamUrl(cfg: DirectStreamConfig): string {
  const host = cfg.host.trim().replace(/^https?:\/\//i, '').replace(/^rtsp:\/\//i, '').replace(/\/+$/, '');
  if (!host) throw new Error('Ingresa una dirección IP o servidor válido.');
  if (!Number.isInteger(cfg.port) || cfg.port < 1 || cfg.port > 65535) {
    throw new Error('El puerto debe estar entre 1 y 65535.');
  }
  const cleanPath = cfg.path.trim().replace(/^\/+/, '');
  const defaultPath =
    cfg.format === 'hls'
      ? 'live/stream.m3u8'
      : cfg.format === 'dash'
        ? 'live/manifest.mpd'
        : cfg.format === 'mpegts'
          ? 'live/stream.ts'
          : cfg.format === 'mp4'
            ? 'video.mp4'
            : 'stream';

  const pathPart = cleanPath || defaultPath;
  return `${cfg.protocol}://${host}:${cfg.port}/${pathPart}`;
}

/**
 * Translates user buffer profile settings into concrete HLS.js & recovery parameters.
 */
export function computeBufferConfig(settings: BufferSettings): {
  label: string;
  minBufferSec: number;
  maxBufferSec: number;
  liveSyncDurationCount: number;
  timeoutMs: number;
  maxRetries: number;
  hlsConfig: {
    maxBufferLength: number;
    maxMaxBufferLength: number;
    backBufferLength: number;
    liveSyncDurationCount: number;
    fragLoadingTimeOut: number;
    manifestLoadingTimeOut: number;
    manifestLoadingMaxRetry: number;
    fragLoadingMaxRetry: number;
    enableWorker: boolean;
    lowLatencyMode: boolean;
  };
} {
  let label = 'Equilibrado';
  let minBufferSec = 10;
  let maxBufferSec = 30;
  let liveSyncDurationCount = 3;
  let timeoutSec = 12;
  let maxRetries = 4;
  let lowLatencyMode = false;

  switch (settings.profile) {
    case 'fast':
      label = 'Rápido';
      minBufferSec = 4;
      maxBufferSec = 12;
      liveSyncDurationCount = 2;
      timeoutSec = 8;
      maxRetries = 2;
      lowLatencyMode = true;
      break;
    case 'balanced':
      label = 'Equilibrado';
      minBufferSec = 10;
      maxBufferSec = 30;
      liveSyncDurationCount = 3;
      timeoutSec = 12;
      maxRetries = 4;
      break;
    case 'stable':
      label = 'Estable';
      minBufferSec = 24;
      maxBufferSec = 60;
      liveSyncDurationCount = 5;
      timeoutSec = 20;
      maxRetries = 7;
      break;
    case 'custom':
      label = 'Personalizado';
      minBufferSec = Math.max(2, Math.min(60, settings.customMinBufferSec));
      maxBufferSec = Math.max(minBufferSec + 2, Math.min(120, settings.customMaxBufferSec));
      liveSyncDurationCount = Math.max(2, Math.min(8, Math.round(minBufferSec / 4)));
      timeoutSec = Math.max(5, Math.min(45, settings.customTimeoutSec));
      maxRetries = Math.max(1, Math.min(12, settings.customRetries));
      lowLatencyMode = minBufferSec <= 6;
      break;
  }

  return {
    label,
    minBufferSec,
    maxBufferSec,
    liveSyncDurationCount,
    timeoutMs: timeoutSec * 1000,
    maxRetries,
    hlsConfig: {
      maxBufferLength: minBufferSec,
      maxMaxBufferLength: maxBufferSec,
      backBufferLength: settings.profile === 'fast' ? 10 : 30,
      liveSyncDurationCount,
      fragLoadingTimeOut: timeoutSec * 1000,
      manifestLoadingTimeOut: timeoutSec * 1000,
      manifestLoadingMaxRetry: maxRetries,
      fragLoadingMaxRetry: maxRetries,
      enableWorker: true,
      lowLatencyMode,
    },
  };
}

/**
 * Formats seconds into HH:MM:SS or MM:SS duration labels.
 */
export function formatTimeClock(epochMs: number): string {
  const d = new Date(epochMs);
  return `${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`;
}
