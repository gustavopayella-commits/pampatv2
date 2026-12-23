import { useState } from 'react';
import JSZip from 'jszip';
import { FileUp, Globe, Loader2, Lock, Network, Server, Trash2, UploadCloud } from 'lucide-react';
import type {
  Channel,
  ContentKind,
  EpgProgram,
  PlaylistSource,
} from '../types/iptv';
import {
  buildDirectStreamUrl,
  buildXtreamUrls,
  detectStreamFormat,
  findDuplicateChannels,
  parseM3U,
  parseXMLTV,
} from '../utils/parsers';

interface PlaylistManagerProps {
  playlists: PlaylistSource[];
  channels: Channel[];
  authToken: string;
  onLockPanel: () => void;
  onAddPlaylist: (source: PlaylistSource, newChannels: Channel[], newEpg?: EpgProgram[]) => void;
  onTogglePlaylist: (playlistId: string) => void;
  onDeletePlaylist: (playlistId: string) => void;
  onRemoveDuplicates: () => void;
}

type ImportTab = 'file' | 'url' | 'xtream' | 'direct';

export function PlaylistManager({
  playlists,
  channels,
  authToken,
  onLockPanel,
  onAddPlaylist,
  onTogglePlaylist,
  onDeletePlaylist,
  onRemoveDuplicates,
}: PlaylistManagerProps) {
  const [tab, setTab] = useState<ImportTab>('file');
  const [busy, setBusy] = useState(false);
  const [feedback, setFeedback] = useState<{ kind: 'ok' | 'err'; text: string } | null>(null);

  // Paste M3U / TXT state
  const [pasteName, setPasteName] = useState('');
  const [pasteContent, setPasteContent] = useState('');

  // URL state
  const [urlName, setUrlName] = useState('');
  const [remoteUrl, setRemoteUrl] = useState('');
  const [autoRefreshMin, setAutoRefreshMin] = useState(360);

  // Xtream state
  const [xtName, setXtName] = useState('');
  const [xtHost, setXtHost] = useState('');
  const [xtPort, setXtPort] = useState('8080');
  const [xtUser, setXtUser] = useState('');
  const [xtPass, setXtPass] = useState('');

  // Direct IP:Port state
  const [dName, setDName] = useState('');
  const [dHost, setDHost] = useState('');
  const [dPort, setDPort] = useState('8080');
  const [dProtocol, setDProtocol] = useState<'http' | 'https' | 'rtsp'>('http');
  const [dFormat, setDFormat] = useState<'hls' | 'mpegts' | 'dash' | 'rtsp' | 'mp4'>('mpegts');
  const [dPath, setDPath] = useState('live/stream.ts');
  const [dGroup, setDGroup] = useState('Países');
  const [dKind, setDKind] = useState<ContentKind>('live');

  const { duplicateIds, duplicateGroups } = findDuplicateChannels(channels);

  const importRawText = (
    name: string,
    text: string,
    type: PlaylistSource['type'],
    sourceLabel: string,
    url?: string,
    autoRefreshMinutes?: number
  ) => {
    const id = `pl-${Date.now()}`;
    const trimmed = text.trim();
    if (trimmed.startsWith('<?xml') || trimmed.includes('<programme')) {
      const epg = parseXMLTV(trimmed);
      if (!epg.length) {
        setFeedback({ kind: 'err', text: 'El archivo XMLTV no contiene bloques <programme> válidos.' });
        return;
      }
      onAddPlaylist(
        {
          id,
          name: name || 'Guía XMLTV importada',
          type,
          sourceLabel,
          url,
          lastUpdated: Date.now(),
          channelCount: 0,
          enabled: true,
        },
        [],
        epg
      );
      setFeedback({ kind: 'ok', text: `Guía EPG cargada: ${epg.length} programas asociados.` });
      return;
    }

    const parsed = parseM3U(trimmed, id, channels.length + 1);
    if (!parsed.length) {
      setFeedback({
        kind: 'err',
        text: 'No se encontraron enlaces HTTP/HTTPS/RTSP válidos en la lista.',
      });
      return;
    }
    onAddPlaylist(
      {
        id,
        name: name || 'Lista IPTV importada',
        type,
        sourceLabel,
        url,
        autoRefreshMinutes,
        lastUpdated: Date.now(),
        channelCount: parsed.length,
        enabled: true,
      },
      parsed
    );
    setFeedback({ kind: 'ok', text: `Lista cargada correctamente: ${parsed.length} canales añadidos.` });
  };

  const handleFileUpload = async (files: FileList | null) => {
    if (!files?.length) return;
    setBusy(true);
    setFeedback(null);
    try {
      const file = files[0];
      const lower = file.name.toLowerCase();

      if (lower.endsWith('.zip')) {
        const zip = await JSZip.loadAsync(await file.arrayBuffer());
        const entries = Object.values(zip.files).filter((f) => !f.dir);
        const allChannels: Channel[] = [];
        const allEpg: EpgProgram[] = [];
        const id = `pl-${Date.now()}`;

        for (const entry of entries) {
          const name = entry.name.toLowerCase();
          if (name.endsWith('.m3u') || name.endsWith('.m3u8') || name.endsWith('.txt')) {
            const content = await entry.async('string');
            allChannels.push(...parseM3U(content, id, channels.length + allChannels.length + 1));
          } else if (name.endsWith('.xml')) {
            const content = await entry.async('string');
            allEpg.push(...parseXMLTV(content));
          }
        }
        if (!allChannels.length && !allEpg.length) {
          setFeedback({ kind: 'err', text: 'El ZIP no contiene listas M3U/M3U8/TXT ni XMLTV compatibles.' });
        } else {
          onAddPlaylist(
            {
              id,
              name: file.name.replace(/\.zip$/i, ''),
              type: 'file',
              sourceLabel: `ZIP · ${file.name}`,
              lastUpdated: Date.now(),
              channelCount: allChannels.length,
              enabled: true,
            },
            allChannels,
            allEpg
          );
          setFeedback({
            kind: 'ok',
            text: `Paquete ZIP procesado: ${allChannels.length} canales y ${allEpg.length} programas EPG.`,
          });
        }
      } else {
        const content = await file.text();
        importRawText(
          file.name.replace(/\.(m3u8?|txt|xml)$/i, ''),
          content,
          'file',
          `Archivo · ${file.name}`
        );
      }
    } catch (err) {
      setFeedback({
        kind: 'err',
        text: err instanceof Error ? err.message : 'Error al procesar el archivo.',
      });
    } finally {
      setBusy(false);
    }
  };

  const handlePasteSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    setFeedback(null);
    if (!pasteContent.trim()) {
      setFeedback({ kind: 'err', text: 'Pega el contenido M3U, M3U8, TXT o XMLTV antes de importar.' });
      return;
    }
    importRawText(pasteName.trim() || 'Lista pegada', pasteContent, 'file', 'Texto manual');
    setPasteName('');
    setPasteContent('');
  };

  const handleUrlSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setFeedback(null);
    if (!remoteUrl.trim()) {
      setFeedback({ kind: 'err', text: 'Ingresa una URL HTTP o HTTPS válida.' });
      return;
    }
    setBusy(true);
    try {
      const resp = await fetch(`/api/proxy?url=${encodeURIComponent(remoteUrl.trim())}`, {
        headers: { Authorization: `Bearer ${authToken}` },
      });
      if (!resp.ok) {
        const body = await resp.json().catch(() => ({}));
        throw new Error(body.error || `Error HTTP ${resp.status}`);
      }
      const text = await resp.text();
      importRawText(
        urlName.trim() || new URL(remoteUrl.trim()).hostname,
        text,
        'url',
        remoteUrl.trim(),
        remoteUrl.trim(),
        autoRefreshMin
      );
      setUrlName('');
      setRemoteUrl('');
    } catch (err) {
      setFeedback({
        kind: 'err',
        text: err instanceof Error ? err.message : 'No se pudo descargar la URL remota.',
      });
    } finally {
      setBusy(false);
    }
  };

  const handleXtreamSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setFeedback(null);
    if (!xtHost.trim() || !xtUser.trim() || !xtPass) {
      setFeedback({ kind: 'err', text: 'Completa servidor, usuario y contraseña de Xtream Codes.' });
      return;
    }
    setBusy(true);
    try {
      const portNum = Number(xtPort) || 8080;
      const urls = buildXtreamUrls({
        serverUrl: xtHost,
        port: portNum,
        username: xtUser,
        password: xtPass,
      });

      const resp = await fetch('/api/xtream', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${authToken}`,
        },
        body: JSON.stringify({
          serverUrl: xtHost.trim(),
          port: portNum,
          username: xtUser.trim(),
          password: xtPass,
        }),
      });
      const data = await resp.json();
      if (!resp.ok) throw new Error(data.error || `Error HTTP ${resp.status}`);

      const id = `pl-xt-${Date.now()}`;
      const imported: Channel[] = [];
      let num = channels.length + 1;
      const u = encodeURIComponent(xtUser.trim());
      const p = encodeURIComponent(xtPass);

      for (const s of data.live || []) {
        const streamUrl = `${data.origin}/live/${u}/${p}/${s.stream_id}.m3u8`;
        imported.push({
          id: `${id}-live-${s.stream_id}`,
          name: s.name || `Canal ${num}`,
          url: streamUrl,
          logo: s.stream_icon || undefined,
          group: s.category_name || 'TV en vivo',
          kind: 'live',
          tvgId: s.epg_channel_id || undefined,
          playlistId: id,
          format: 'hls',
          protocol: data.origin.startsWith('https') ? 'https' : 'http',
          isDirectIp: detectStreamFormat(streamUrl).isDirectIp,
          number: num++,
        });
      }

      for (const v of data.vod || []) {
        const ext = v.container_extension || 'mp4';
        const streamUrl = `${data.origin}/movie/${u}/${p}/${v.stream_id}.${ext}`;
        imported.push({
          id: `${id}-vod-${v.stream_id}`,
          name: v.name || `Película ${num}`,
          url: streamUrl,
          logo: v.stream_icon || undefined,
          group: v.category_name || 'Películas',
          kind: 'movie',
          playlistId: id,
          format: ext === 'mkv' ? 'mkv' : 'mp4',
          protocol: data.origin.startsWith('https') ? 'https' : 'http',
          isDirectIp: detectStreamFormat(streamUrl).isDirectIp,
          number: num++,
        });
      }

      for (const ser of data.series || []) {
        imported.push({
          id: `${id}-ser-${ser.series_id}`,
          name: ser.name || `Serie ${num}`,
          url: `${data.origin}/series/${u}/${p}/${ser.series_id}.m3u8`,
          logo: ser.cover || undefined,
          group: ser.category_name || 'Series',
          kind: 'series',
          playlistId: id,
          format: 'hls',
          protocol: data.origin.startsWith('https') ? 'https' : 'http',
          isDirectIp: false,
          number: num++,
          synopsis: ser.plot || undefined,
        });
      }

      onAddPlaylist(
        {
          id,
          name: xtName.trim() || `Xtream · ${xtUser.trim()}`,
          type: 'xtream',
          sourceLabel: urls.baseUrl,
          epgUrl: data.epgUrl || urls.epgUrl,
          xtreamHost: xtHost.trim(),
          xtreamPort: portNum,
          xtreamUser: xtUser.trim(),
          lastUpdated: Date.now(),
          channelCount: imported.length,
          enabled: true,
        },
        imported
      );
      setFeedback({
        kind: 'ok',
        text: `Cuenta Xtream conectada: ${imported.length} elementos cargados (TV, VOD y Series).`,
      });
    } catch (err) {
      setFeedback({
        kind: 'err',
        text: err instanceof Error ? err.message : 'No se pudo autenticar con el servidor Xtream.',
      });
    } finally {
      setBusy(false);
    }
  };

  const handleDirectSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    setFeedback(null);
    try {
      const url = buildDirectStreamUrl({
        name: dName.trim() || `${dHost}:${dPort}`,
        host: dHost,
        port: Number(dPort),
        protocol: dProtocol,
        path: dPath,
        format: dFormat,
        group: dGroup,
        kind: dKind,
      });
      const id = `pl-dir-${Date.now()}`;
      const detected = detectStreamFormat(url);
      const ch: Channel = {
        id: `${id}-ch`,
        name: dName.trim() || `Directo ${dHost}:${dPort}`,
        url,
        group: dGroup,
        kind: dKind,
        playlistId: id,
        format: detected.format,
        protocol: detected.protocol,
        isDirectIp: detected.isDirectIp,
        number: channels.length + 1,
      };
      onAddPlaylist(
        {
          id,
          name: ch.name,
          type: 'direct',
          sourceLabel: url,
          lastUpdated: Date.now(),
          channelCount: 1,
          enabled: true,
        },
        [ch]
      );
      setFeedback({ kind: 'ok', text: `Conexión directa añadida: ${url}` });
      setDName('');
      setDHost('');
    } catch (err) {
      setFeedback({ kind: 'err', text: err instanceof Error ? err.message : 'Datos inválidos.' });
    }
  };

  const tabs: { id: ImportTab; label: string; icon: React.ReactNode }[] = [
    { id: 'file', label: 'Archivo / ZIP', icon: <FileUp className="h-4 w-4" /> },
    { id: 'url', label: 'URL HTTP/HTTPS', icon: <Globe className="h-4 w-4" /> },
    { id: 'xtream', label: 'Xtream Codes', icon: <Server className="h-4 w-4" /> },
    { id: 'direct', label: 'IP y Puerto', icon: <Network className="h-4 w-4" /> },
  ];

  return (
    <div className="space-y-8">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="font-display text-3xl font-bold text-white">Administrador de listas IPTV</h1>
          <p className="mt-1.5 text-sm text-slate-400">
            Importa y gestiona múltiples fuentes simultáneamente: M3U, M3U8, TXT, XMLTV, ZIP, URL remota, Xtream Codes o IP:Puerto.
          </p>
        </div>
        <button
          type="button"
          onClick={onLockPanel}
          className="flex items-center gap-1.5 rounded-lg border border-white/15 bg-white/[0.04] px-3 py-2 text-xs font-medium text-slate-200 hover:bg-white/[0.08]"
        >
          <Lock className="h-3.5 w-3.5 text-[#00FF87]" />
          Bloquear panel
        </button>
      </div>

      {/* Method segmented tabs */}
      <div className="flex flex-wrap gap-2 rounded-xl border border-white/[0.08] bg-[#0B1018] p-1.5">
        {tabs.map((t) => (
          <button
            key={t.id}
            type="button"
            onClick={() => {
              setTab(t.id);
              setFeedback(null);
            }}
            className={`flex flex-1 min-w-[140px] items-center justify-center gap-2 rounded-lg px-4 py-2.5 text-sm font-medium transition-colors whitespace-nowrap ${
              tab === t.id
                ? 'bg-[#151F30] text-[#00FF87] border border-[#00FF87]/35'
                : 'text-slate-400 border border-transparent hover:text-white'
            }`}
          >
            {t.icon}
            {t.label}
          </button>
        ))}
      </div>

      {feedback && (
        <div
          role="status"
          className={`rounded-xl border px-4 py-3 text-sm ${
            feedback.kind === 'ok'
              ? 'border-[#00FF87]/30 bg-[#00FF87]/10 text-[#00FF87]'
              : 'border-rose-500/35 bg-rose-500/10 text-rose-300'
          }`}
        >
          {feedback.text}
        </div>
      )}

      {/* Import Form Panel */}
      <section className="rounded-xl border border-white/[0.08] bg-[#0D131E] p-6">
        {tab === 'file' && (
          <div className="grid gap-6 lg:grid-cols-2">
            <div>
              <h2 className="font-display text-lg font-semibold text-white">Subir archivo local</h2>
              <p className="mt-1 text-xs text-slate-400">
                Compatible con .m3u, .m3u8, .txt, .xml (XMLTV) y paquetes .zip con listas relacionadas.
              </p>
              <label className="mt-4 flex cursor-pointer flex-col items-center justify-center rounded-xl border border-dashed border-white/20 bg-[#080C13] p-8 text-center transition-colors hover:border-[#00D4FF]/60">
                <UploadCloud className="h-9 w-9 text-[#00D4FF]" />
                <span className="mt-3 text-sm font-medium text-white">
                  {busy ? 'Procesando archivo…' : 'Selecciona un archivo o arrástralo aquí'}
                </span>
                <span className="mt-1 text-xs text-slate-500">M3U · M3U8 · TXT · XMLTV · ZIP</span>
                <input
                  type="file"
                  accept=".m3u,.m3u8,.txt,.xml,.zip"
                  className="sr-only"
                  onChange={(e) => void handleFileUpload(e.target.files)}
                />
              </label>
            </div>

            <form onSubmit={handlePasteSubmit} className="flex flex-col gap-3">
              <h2 className="font-display text-lg font-semibold text-white">Pegar lista M3U / TXT / XMLTV</h2>
              <label className="text-xs text-slate-400">
                Nombre de la lista
                <input
                  type="text"
                  value={pasteName}
                  onChange={(e) => setPasteName(e.target.value)}
                  placeholder="Ej: Mi Lista Deportes"
                  className="mt-1 w-full rounded-lg border border-white/10 bg-[#080C13] px-3 py-2 text-sm text-white placeholder:text-slate-500 focus:border-[#00FF87] focus:outline-none"
                />
              </label>
              <label className="text-xs text-slate-400">
                Contenido
                <textarea
                  rows={5}
                  value={pasteContent}
                  onChange={(e) => setPasteContent(e.target.value)}
                  placeholder={`#EXTM3U\n#EXTINF:-1 group-title="Deportes",Canal Ejemplo\nhttps://servidor.com/live/index.m3u8`}
                  className="mt-1 w-full rounded-lg border border-white/10 bg-[#080C13] px-3 py-2 font-mono text-xs text-white placeholder:text-slate-600 focus:border-[#00FF87] focus:outline-none"
                />
              </label>
              <button
                type="submit"
                className="self-start rounded-lg bg-[#00FF87] px-5 py-2.5 text-sm font-semibold text-[#05070B] transition-opacity hover:opacity-90"
              >
                Importar lista
              </button>
            </form>
          </div>
        )}

        {tab === 'url' && (
          <form onSubmit={(e) => void handleUrlSubmit(e)} className="grid gap-4 md:grid-cols-2">
            <label className="text-xs text-slate-400">
              Nombre descriptivo
              <input
                type="text"
                value={urlName}
                onChange={(e) => setUrlName(e.target.value)}
                placeholder="Lista Remota Principal"
                className="mt-1.5 w-full rounded-lg border border-white/10 bg-[#080C13] px-3 py-2.5 text-sm text-white focus:border-[#00FF87] focus:outline-none"
              />
            </label>
            <label className="text-xs text-slate-400">
              Actualización automática (minutos)
              <input
                type="number"
                min={30}
                max={10080}
                value={autoRefreshMin}
                onChange={(e) => setAutoRefreshMin(Number(e.target.value))}
                className="mt-1.5 w-full rounded-lg border border-white/10 bg-[#080C13] px-3 py-2.5 text-sm text-white tabular-nums focus:border-[#00FF87] focus:outline-none"
              />
            </label>
            <label className="text-xs text-slate-400 md:col-span-2">
              URL HTTP / HTTPS (M3U, M3U8, TXT o XMLTV)
              <input
                type="url"
                required
                value={remoteUrl}
                onChange={(e) => setRemoteUrl(e.target.value)}
                placeholder="https://ejemplo.com/playlist.m3u8"
                className="mt-1.5 w-full rounded-lg border border-white/10 bg-[#080C13] px-3 py-2.5 font-mono text-sm text-white focus:border-[#00FF87] focus:outline-none"
              />
            </label>
            <div className="md:col-span-2">
              <button
                type="submit"
                disabled={busy}
                className="flex items-center gap-2 rounded-lg bg-[#00FF87] px-5 py-2.5 text-sm font-semibold text-[#05070B] disabled:opacity-60"
              >
                {busy && <Loader2 className="h-4 w-4 animate-spin" />}
                Descargar y cargar lista
              </button>
            </div>
          </form>
        )}

        {tab === 'xtream' && (
          <form onSubmit={(e) => void handleXtreamSubmit(e)} className="grid gap-4 md:grid-cols-2">
            <label className="text-xs text-slate-400 md:col-span-2">
              Nombre del proveedor (opcional)
              <input
                type="text"
                value={xtName}
                onChange={(e) => setXtName(e.target.value)}
                placeholder="Ej: Xtream Hogar"
                className="mt-1.5 w-full rounded-lg border border-white/10 bg-[#080C13] px-3 py-2.5 text-sm text-white focus:border-[#00FF87] focus:outline-none"
              />
            </label>
            <label className="text-xs text-slate-400">
              URL del servidor
              <input
                type="text"
                required
                value={xtHost}
                onChange={(e) => setXtHost(e.target.value)}
                placeholder="http://servidor-xtream.com"
                className="mt-1.5 w-full rounded-lg border border-white/10 bg-[#080C13] px-3 py-2.5 font-mono text-sm text-white focus:border-[#00FF87] focus:outline-none"
              />
            </label>
            <label className="text-xs text-slate-400">
              Puerto personalizado
              <input
                type="number"
                min={1}
                max={65535}
                value={xtPort}
                onChange={(e) => setXtPort(e.target.value)}
                className="mt-1.5 w-full rounded-lg border border-white/10 bg-[#080C13] px-3 py-2.5 font-mono text-sm text-white tabular-nums focus:border-[#00FF87] focus:outline-none"
              />
            </label>
            <label className="text-xs text-slate-400">
              Usuario
              <input
                type="text"
                required
                value={xtUser}
                onChange={(e) => setXtUser(e.target.value)}
                placeholder="usuario"
                className="mt-1.5 w-full rounded-lg border border-white/10 bg-[#080C13] px-3 py-2.5 text-sm text-white focus:border-[#00FF87] focus:outline-none"
              />
            </label>
            <label className="text-xs text-slate-400">
              Contraseña
              <input
                type="password"
                required
                value={xtPass}
                onChange={(e) => setXtPass(e.target.value)}
                placeholder="••••••••"
                className="mt-1.5 w-full rounded-lg border border-white/10 bg-[#080C13] px-3 py-2.5 text-sm text-white focus:border-[#00FF87] focus:outline-none"
              />
            </label>
            <div className="md:col-span-2">
              <button
                type="submit"
                disabled={busy}
                className="flex items-center gap-2 rounded-lg bg-[#00FF87] px-5 py-2.5 text-sm font-semibold text-[#05070B] disabled:opacity-60"
              >
                {busy && <Loader2 className="h-4 w-4 animate-spin" />}
                Conectar Xtream Codes
              </button>
            </div>
          </form>
        )}

        {tab === 'direct' && (
          <form onSubmit={handleDirectSubmit} className="grid gap-4 md:grid-cols-3">
            <label className="text-xs text-slate-400">
              Nombre del canal
              <input
                type="text"
                value={dName}
                onChange={(e) => setDName(e.target.value)}
                placeholder="Ej: Canal IP Casa"
                className="mt-1.5 w-full rounded-lg border border-white/10 bg-[#080C13] px-3 py-2.5 text-sm text-white focus:border-[#00FF87] focus:outline-none"
              />
            </label>
            <label className="text-xs text-slate-400">
              Dirección IP o host
              <input
                type="text"
                required
                value={dHost}
                onChange={(e) => setDHost(e.target.value)}
                placeholder="198.51.100.25"
                className="mt-1.5 w-full rounded-lg border border-white/10 bg-[#080C13] px-3 py-2.5 font-mono text-sm text-white focus:border-[#00FF87] focus:outline-none"
              />
            </label>
            <label className="text-xs text-slate-400">
              Puerto
              <input
                type="number"
                min={1}
                max={65535}
                value={dPort}
                onChange={(e) => setDPort(e.target.value)}
                className="mt-1.5 w-full rounded-lg border border-white/10 bg-[#080C13] px-3 py-2.5 font-mono text-sm text-white tabular-nums focus:border-[#00FF87] focus:outline-none"
              />
            </label>
            <label className="text-xs text-slate-400">
              Protocolo
              <select
                value={dProtocol}
                onChange={(e) => setDProtocol(e.target.value as 'http' | 'https' | 'rtsp')}
                className="mt-1.5 w-full rounded-lg border border-white/10 bg-[#080C13] px-3 py-2.5 text-sm text-white"
              >
                <option value="http">HTTP</option>
                <option value="https">HTTPS</option>
                <option value="rtsp">RTSP (Android LibVLC)</option>
              </select>
            </label>
            <label className="text-xs text-slate-400">
              Formato
              <select
                value={dFormat}
                onChange={(e) => setDFormat(e.target.value as 'hls' | 'mpegts' | 'dash' | 'rtsp' | 'mp4')}
                className="mt-1.5 w-full rounded-lg border border-white/10 bg-[#080C13] px-3 py-2.5 text-sm text-white"
              >
                <option value="mpegts">MPEG-TS (.ts)</option>
                <option value="hls">HLS (.m3u8)</option>
                <option value="dash">DASH (.mpd)</option>
                <option value="rtsp">RTSP</option>
                <option value="mp4">MP4</option>
              </select>
            </label>
            <label className="text-xs text-slate-400">
              Categoría
              <input
                type="text"
                value={dGroup}
                onChange={(e) => setDGroup(e.target.value)}
                className="mt-1.5 w-full rounded-lg border border-white/10 bg-[#080C13] px-3 py-2.5 text-sm text-white"
              />
            </label>
            <label className="text-xs text-slate-400 md:col-span-2">
              Ruta del flujo
              <input
                type="text"
                value={dPath}
                onChange={(e) => setDPath(e.target.value)}
                className="mt-1.5 w-full rounded-lg border border-white/10 bg-[#080C13] px-3 py-2.5 font-mono text-sm text-white"
              />
            </label>
            <label className="text-xs text-slate-400">
              Tipo
              <select
                value={dKind}
                onChange={(e) => setDKind(e.target.value as ContentKind)}
                className="mt-1.5 w-full rounded-lg border border-white/10 bg-[#080C13] px-3 py-2.5 text-sm text-white"
              >
                <option value="live">TV en vivo</option>
                <option value="movie">Película VOD</option>
                <option value="series">Serie</option>
              </select>
            </label>
            <div className="md:col-span-3">
              <button
                type="submit"
                className="rounded-lg bg-[#00FF87] px-5 py-2.5 text-sm font-semibold text-[#05070B]"
              >
                Añadir conexión directa
              </button>
            </div>
          </form>
        )}
      </section>

      {/* Active Playlists + Duplicate Check */}
      <div className="grid gap-6 lg:grid-cols-3">
        <section className="rounded-xl border border-white/[0.08] bg-[#0D131E] p-6 lg:col-span-2">
          <h2 className="font-display text-lg font-semibold text-white">Listas activas ({playlists.length})</h2>
          <div className="mt-4 divide-y divide-white/[0.06]">
            {playlists.length === 0 ? (
              <p className="py-6 text-sm text-slate-500">
                No hay listas cargadas todavía. Usa cualquiera de las 4 pestañas de arriba para importar tu primera lista.
              </p>
            ) : (
              playlists.map((pl) => (
                <div key={pl.id} className="flex flex-wrap items-center justify-between gap-3 py-3.5">
                  <div className="min-w-0">
                    <div className="flex items-center gap-2">
                      <span className="truncate text-sm font-semibold text-white">{pl.name}</span>
                    </div>
                    <p className="mt-0.5 truncate text-xs text-slate-400">
                      {pl.type.toUpperCase()} · {pl.channelCount} canales · {pl.sourceLabel}
                    </p>
                  </div>
                  <div className="flex items-center gap-2">
                    <button
                      type="button"
                      onClick={() => onTogglePlaylist(pl.id)}
                      className={`rounded-lg border px-3 py-1.5 text-xs font-medium ${
                        pl.enabled
                          ? 'border-[#00FF87]/35 bg-[#00FF87]/10 text-[#00FF87]'
                          : 'border-white/10 bg-white/[0.03] text-slate-400'
                      }`}
                    >
                      {pl.enabled ? 'Activa' : 'Pausada'}
                    </button>
                    <button
                      type="button"
                      aria-label={`Eliminar lista ${pl.name}`}
                      onClick={() => onDeletePlaylist(pl.id)}
                      className="flex h-8 w-8 items-center justify-center rounded-lg border border-white/10 text-slate-400 hover:border-rose-500/40 hover:text-rose-300"
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                    </button>
                  </div>
                </div>
              ))
            )}
          </div>
        </section>

        <section className="rounded-xl border border-white/[0.08] bg-[#0D131E] p-6">
          <h2 className="font-display text-lg font-semibold text-white">Detección de duplicados</h2>
          <p className="mt-1 text-xs text-slate-400">
            Analiza URLs idénticas y canales repetidos en la misma categoría.
          </p>
          <div className="mt-4 tabular-nums font-display text-3xl font-bold text-white">
            {duplicateIds.size}
          </div>
          <p className="text-xs text-slate-500">
            {duplicateIds.size === 0
              ? 'No se detectaron canales duplicados.'
              : `${duplicateGroups.length} grupo(s) con repeticiones.`}
          </p>
          {duplicateIds.size > 0 && (
            <button
              type="button"
              onClick={onRemoveDuplicates}
              className="mt-4 w-full rounded-lg border border-amber-500/35 bg-amber-500/10 px-4 py-2 text-xs font-semibold text-amber-300 hover:bg-amber-500/20"
            >
              Limpiar {duplicateIds.size} duplicado(s)
            </button>
          )}
        </section>
      </div>
    </div>
  );
}
