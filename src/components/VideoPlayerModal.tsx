import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import Hls from 'hls.js';
import {
  Activity,
  ChevronDown,
  ChevronUp,
  Heart,
  ListVideo,
  Maximize2,
  Minimize2,
  Pause,
  Play,
  RefreshCw,
  Volume2,
  VolumeX,
  X,
} from 'lucide-react';
import type {
  AppSettings,
  AspectRatioMode,
  BufferProfile,
  Channel,
  EpgProgram,
  PlaybackTelemetry,
  PlayerEngine,
} from '../types/iptv';
import { computeBufferConfig, formatTimeClock, matchEpgToChannel } from '../utils/parsers';

interface VideoPlayerModalProps {
  channel: Channel;
  channels: Channel[];
  epgPrograms: EpgProgram[];
  settings: AppSettings;
  isFavorite: boolean;
  onClose: () => void;
  onSelectChannel: (channel: Channel) => void;
  onToggleFavorite: (channelId: string) => void;
  onUpdateSettings: (patch: Partial<AppSettings>) => void;
  onRecordHistory: (channel: Channel, durationSec: number) => void;
}

const ASPECT_LABELS: Record<AspectRatioMode, string> = {
  contain: 'Ajustar',
  cover: 'Rellenar',
  fill: 'Estirar',
  '16:9': '16:9',
  '4:3': '4:3',
};

const BUFFER_LABELS: Record<BufferProfile, string> = {
  fast: 'Rápido',
  balanced: 'Equilibrado',
  stable: 'Estable',
  custom: 'Personalizado',
};

export function VideoPlayerModal({
  channel,
  channels,
  epgPrograms,
  settings,
  isFavorite,
  onClose,
  onSelectChannel,
  onToggleFavorite,
  onUpdateSettings,
  onRecordHistory,
}: VideoPlayerModalProps) {
  const containerRef = useRef<HTMLDivElement>(null);
  const videoRef = useRef<HTMLVideoElement>(null);
  const hlsRef = useRef<Hls | null>(null);
  const openedAtRef = useRef<number>(Date.now());
  const retryCountRef = useRef<number>(0);

  const [engineChoice, setEngineChoice] = useState<PlayerEngine>(settings.preferredEngine);
  const [aspectMode, setAspectMode] = useState<AspectRatioMode>(settings.defaultAspectRatio);
  const [isPlaying, setIsPlaying] = useState(true);
  const [volume, setVolume] = useState(0.85);
  const [muted, setMuted] = useState(false);
  const [isFullscreen, setIsFullscreen] = useState(false);
  const [showSidebar, setShowSidebar] = useState(true);
  const [showTelemetry, setShowTelemetry] = useState(false);
  const [sideQuery, setSideQuery] = useState('');
  const [reconnectToken, setReconnectToken] = useState(0);

  const [levels, setLevels] = useState<{ index: number; label: string }[]>([]);
  const [currentLevel, setCurrentLevel] = useState<number>(-1);
  const [audioTracks, setAudioTracks] = useState<{ index: number; label: string }[]>([]);
  const [currentAudio, setCurrentAudio] = useState<number>(-1);
  const [subtitleTracks, setSubtitleTracks] = useState<{ index: number; label: string }[]>([]);
  const [currentSubtitle, setCurrentSubtitle] = useState<number>(-1);

  const [telemetry, setTelemetry] = useState<PlaybackTelemetry>({
    engineActive: 'HLS.js',
    formatDetected: channel.format,
    protocol: channel.protocol,
    resolution: channel.resolutionHint ?? 'Detectando…',
    codec: channel.codecHint ?? 'H.264',
    audioCodec: channel.audioHint ?? 'AAC',
    bufferSeconds: 0,
    bandwidthMbps: 0,
    latencyMs: 0,
    droppedFrames: 0,
    retriesUsed: 0,
    status: 'connecting',
  });

  const bufferCfg = useMemo(() => computeBufferConfig(settings.buffer), [settings.buffer]);
  const epgInfo = useMemo(() => matchEpgToChannel(channel, epgPrograms, Date.now()), [channel, epgPrograms]);

  const filteredSideChannels = useMemo(() => {
    const q = sideQuery.trim().toLowerCase();
    return channels.filter((c) => !c.hidden && (!q || c.name.toLowerCase().includes(q) || c.group.toLowerCase().includes(q)));
  }, [channels, sideQuery]);

  const stepChannel = useCallback(
    (delta: number) => {
      const list = channels.filter((c) => !c.hidden);
      if (!list.length) return;
      const idx = list.findIndex((c) => c.id === channel.id);
      const nextIdx = (idx + delta + list.length) % list.length;
      onSelectChannel(list[nextIdx]);
    },
    [channels, channel.id, onSelectChannel]
  );

  // Record watch duration when switching channels or closing
  useEffect(() => {
    openedAtRef.current = Date.now();
    return () => {
      const sec = Math.max(1, Math.round((Date.now() - openedAtRef.current) / 1000));
      onRecordHistory(channel, sec);
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [channel.id]);

  // Keyboard / TV Remote DPAD shortcuts
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if ((e.target as HTMLElement)?.tagName === 'INPUT') return;
      if (e.key === 'Escape') onClose();
      else if (e.key === 'PageUp' || (e.shiftKey && e.key === 'ArrowUp')) {
        e.preventDefault();
        stepChannel(-1);
      } else if (e.key === 'PageDown' || (e.shiftKey && e.key === 'ArrowDown')) {
        e.preventDefault();
        stepChannel(1);
      } else if (e.key === ' ') {
        e.preventDefault();
        const v = videoRef.current;
        if (!v) return;
        if (v.paused) {
          void v.play();
          setIsPlaying(true);
        } else {
          v.pause();
          setIsPlaying(false);
        }
      } else if (e.key.toLowerCase() === 'm') {
        setMuted((prev) => !prev);
      } else if (e.key.toLowerCase() === 'i') {
        setShowTelemetry((prev) => !prev);
      }
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [onClose, stepChannel]);

  // Sync volume & mute to video element
  useEffect(() => {
    const v = videoRef.current;
    if (!v) return;
    v.volume = volume;
    v.muted = muted;
  }, [volume, muted]);

  // Hybrid Playback Engine (HLS.js + Native HTML5 fallback + Auto-retry)
  useEffect(() => {
    const video = videoRef.current;
    if (!video) return;

    retryCountRef.current = 0;
    setLevels([]);
    setAudioTracks([]);
    setSubtitleTracks([]);
    setCurrentLevel(-1);
    setCurrentAudio(-1);
    setCurrentSubtitle(-1);

    if (hlsRef.current) {
      hlsRef.current.destroy();
      hlsRef.current = null;
    }

    const startTime = performance.now();
    const isHlsLike =
      channel.format === 'hls' || channel.url.toLowerCase().includes('.m3u8');

    const startNative = (reason?: string) => {
      setTelemetry((prev) => ({
        ...prev,
        engineActive: reason ? `Nativo HTML5 (fallback)` : 'Nativo HTML5',
        status: 'connecting',
        errorMessage: undefined,
      }));
      video.src = channel.url;
      video.play().then(() => {
        setIsPlaying(true);
        setTelemetry((prev) => ({
          ...prev,
          status: 'playing',
          latencyMs: Math.round(performance.now() - startTime),
        }));
      }).catch(() => {
        setIsPlaying(false);
        setTelemetry((prev) => ({
          ...prev,
          status: 'error',
          errorMessage:
            channel.format === 'rtsp' || channel.format === 'mkv' || channel.format === 'mpegts'
              ? `El navegador no decodifica ${channel.format.toUpperCase()} directamente. En el APK Android de PaMpATv se reproduce con LibVLC.`
              : 'No se pudo iniciar la señal. Verifica el enlace o intenta reconectar.',
        }));
      });
    };

    const preferNative =
      engineChoice === 'native' ||
      (!isHlsLike && engineChoice !== 'hlsjs') ||
      engineChoice === 'libvlc';

    if (!preferNative && Hls.isSupported() && isHlsLike) {
      const hls = new Hls(bufferCfg.hlsConfig);
      hlsRef.current = hls;

      setTelemetry((prev) => ({
        ...prev,
        engineActive: 'HLS.js (Media3 Web)',
        formatDetected: channel.format,
        protocol: channel.protocol,
        status: 'connecting',
        errorMessage: undefined,
        retriesUsed: 0,
      }));

      hls.loadSource(channel.url);
      hls.attachMedia(video);

      hls.on(Hls.Events.MANIFEST_PARSED, (_evt, data) => {
        const latency = Math.round(performance.now() - startTime);
        setLevels(
          data.levels.map((lvl, idx) => ({
            index: idx,
            label: lvl.height ? `${lvl.height}p · ${(lvl.bitrate / 1_000_000).toFixed(1)} Mbps` : `Nivel ${idx + 1}`,
          }))
        );
        setAudioTracks(
          hls.audioTracks.map((t, idx) => ({
            index: idx,
            label: t.name || t.lang || `Audio ${idx + 1}`,
          }))
        );
        setSubtitleTracks(
          hls.subtitleTracks.map((t, idx) => ({
            index: idx,
            label: t.name || t.lang || `Subtítulo ${idx + 1}`,
          }))
        );
        setTelemetry((prev) => ({
          ...prev,
          latencyMs: latency,
          codec: data.levels[0]?.videoCodec || prev.codec,
          audioCodec: data.levels[0]?.audioCodec || prev.audioCodec,
          resolution: data.levels[0]?.height
            ? `${data.levels[0].width}×${data.levels[0].height}`
            : prev.resolution,
        }));
        video.play().then(() => setIsPlaying(true)).catch(() => setIsPlaying(false));
      });

      hls.on(Hls.Events.LEVEL_SWITCHED, (_evt, data) => {
        const lvl = hls.levels[data.level];
        if (lvl) {
          setTelemetry((prev) => ({
            ...prev,
            resolution: lvl.height ? `${lvl.width}×${lvl.height}` : prev.resolution,
            bandwidthMbps: Number(((hls.bandwidthEstimate || lvl.bitrate || 0) / 1_000_000).toFixed(2)),
          }));
        }
      });

      hls.on(Hls.Events.ERROR, (_evt, data) => {
        if (!data.fatal) return;
        if (settings.autoReconnect && retryCountRef.current < bufferCfg.maxRetries) {
          retryCountRef.current += 1;
          setTelemetry((prev) => ({
            ...prev,
            status: 'reconnecting',
            retriesUsed: retryCountRef.current,
          }));
          if (data.type === Hls.ErrorTypes.NETWORK_ERROR) {
            hls.startLoad();
          } else if (data.type === Hls.ErrorTypes.MEDIA_ERROR) {
            hls.recoverMediaError();
          } else {
            hls.destroy();
            if (settings.autoFallbackEngine) startNative('error-fallback');
          }
        } else if (settings.autoFallbackEngine) {
          hls.destroy();
          startNative('error-fallback');
        } else {
          setTelemetry((prev) => ({
            ...prev,
            status: 'error',
            errorMessage: `Error de flujo (${data.details}). Usa "Reconectar" o cambia de motor.`,
          }));
        }
      });
    } else {
      startNative();
    }

    const statsInterval = window.setInterval(() => {
      const v = videoRef.current;
      if (!v) return;
      let buf = 0;
      if (v.buffered.length > 0) {
        buf = Math.max(0, v.buffered.end(v.buffered.length - 1) - v.currentTime);
      }
      const quality = (v as HTMLVideoElement & { getVideoPlaybackQuality?: () => { droppedVideoFrames: number } }).getVideoPlaybackQuality?.();
      setTelemetry((prev) => ({
        ...prev,
        bufferSeconds: Number(buf.toFixed(1)),
        droppedFrames: quality?.droppedVideoFrames ?? prev.droppedFrames,
        resolution: v.videoWidth ? `${v.videoWidth}×${v.videoHeight}` : prev.resolution,
        bandwidthMbps:
          hlsRef.current?.bandwidthEstimate
            ? Number((hlsRef.current.bandwidthEstimate / 1_000_000).toFixed(2))
            : prev.bandwidthMbps,
      }));
    }, 1000);

    return () => {
      window.clearInterval(statsInterval);
      if (hlsRef.current) {
        hlsRef.current.destroy();
        hlsRef.current = null;
      }
    };
  }, [channel.id, channel.url, channel.format, channel.protocol, engineChoice, bufferCfg, settings.autoReconnect, settings.autoFallbackEngine, reconnectToken]);

  const toggleFullscreen = async () => {
    try {
      if (!document.fullscreenElement && containerRef.current) {
        await containerRef.current.requestFullscreen();
        setIsFullscreen(true);
      } else if (document.fullscreenElement) {
        await document.exitFullscreen();
        setIsFullscreen(false);
      }
    } catch {
      // Ignore fullscreen denial in sandboxed iframes
    }
  };

  const aspectClass =
    aspectMode === 'cover'
      ? 'object-cover'
      : aspectMode === 'fill'
        ? 'object-fill'
        : aspectMode === '4:3'
          ? 'object-contain aspect-[4/3] max-h-full'
          : aspectMode === '16:9'
            ? 'object-contain aspect-video max-h-full'
            : 'object-contain';

  const statusText: Record<PlaybackTelemetry['status'], string> = {
    idle: 'En espera',
    connecting: 'Conectando',
    playing: 'En reproducción',
    buffering: 'Búfer',
    reconnecting: `Reconectando (${telemetry.retriesUsed})`,
    error: 'Sin señal',
  };

  return (
    <div
      ref={containerRef}
      role="dialog"
      aria-modal="true"
      aria-label={`Reproductor: ${channel.name}`}
      className="fixed inset-0 z-50 flex bg-[#05070B]"
    >
      <div className="relative flex min-w-0 flex-1 flex-col bg-black">
        {/* Top bar inside player */}
        <div className="flex flex-wrap items-center justify-between gap-3 border-b border-white/[0.08] bg-[#070B12]/95 px-4 py-3">
          <div className="flex min-w-0 items-center gap-3">
            <span className="tabular-nums font-mono text-xs text-[#00D4FF]">
              CH {String(channel.number).padStart(2, '0')}
            </span>
            <h2 className="truncate font-display text-lg font-semibold text-white">
              {channel.name}
            </h2>
            <span className="hidden text-xs text-slate-400 sm:inline">
              · {statusText[telemetry.status]} · {telemetry.engineActive}
            </span>
          </div>

          <div className="flex items-center gap-1.5">
            <button
              type="button"
              onClick={() => onToggleFavorite(channel.id)}
              aria-label={isFavorite ? 'Quitar de favoritos' : 'Agregar a favoritos'}
              className={`flex h-9 items-center gap-1.5 rounded-lg border px-3 text-xs font-medium transition-colors whitespace-nowrap shrink-0 ${
                isFavorite
                  ? 'border-[#00FF87]/40 bg-[#00FF87]/10 text-[#00FF87]'
                  : 'border-white/10 bg-white/[0.03] text-slate-300 hover:bg-white/[0.08]'
              }`}
            >
              <Heart className={`h-3.5 w-3.5 ${isFavorite ? 'fill-current' : ''}`} />
              Favorito
            </button>
            <button
              type="button"
              onClick={() => setShowTelemetry((v) => !v)}
              className={`flex h-9 items-center gap-1.5 rounded-lg border px-3 text-xs font-medium transition-colors whitespace-nowrap shrink-0 ${
                showTelemetry
                  ? 'border-[#00D4FF]/50 bg-[#00D4FF]/10 text-[#00D4FF]'
                  : 'border-white/10 bg-white/[0.03] text-slate-300 hover:bg-white/[0.08]'
              }`}
            >
              <Activity className="h-3.5 w-3.5" />
              Datos técnicos
            </button>
            <button
              type="button"
              onClick={() => setShowSidebar((v) => !v)}
              className="hidden h-9 items-center gap-1.5 rounded-lg border border-white/10 bg-white/[0.03] px-3 text-xs font-medium text-slate-300 transition-colors hover:bg-white/[0.08] whitespace-nowrap shrink-0 lg:flex"
            >
              <ListVideo className="h-3.5 w-3.5" />
              Canales
            </button>
            <button
              type="button"
              onClick={onClose}
              aria-label="Cerrar reproductor"
              className="flex h-9 w-9 items-center justify-center rounded-lg border border-white/10 bg-white/[0.04] text-slate-200 transition-colors hover:bg-white/10"
            >
              <X className="h-4 w-4" />
            </button>
          </div>
        </div>

        {/* Video viewport */}
        <div className="relative flex flex-1 items-center justify-center overflow-hidden bg-black">
          <video
            ref={videoRef}
            playsInline
            autoPlay
            onPlaying={() => setTelemetry((p) => ({ ...p, status: 'playing', errorMessage: undefined }))}
            onWaiting={() => setTelemetry((p) => ({ ...p, status: 'buffering' }))}
            onPause={() => setIsPlaying(false)}
            onPlay={() => setIsPlaying(true)}
            className={`h-full w-full ${aspectClass}`}
          />

          {telemetry.status === 'error' && (
            <div className="absolute inset-0 flex items-center justify-center bg-[#05070B]/90 p-6">
              <div className="max-w-md rounded-xl border border-white/10 bg-[#0D131E] p-6 text-center">
                <p className="font-display text-lg font-semibold text-white">No se pudo reproducir el flujo</p>
                <p className="mt-2 text-sm text-slate-400">{telemetry.errorMessage}</p>
                <div className="mt-5 flex flex-wrap justify-center gap-2">
                  <button
                    type="button"
                    onClick={() => setReconnectToken((n) => n + 1)}
                    className="flex items-center gap-2 rounded-lg bg-[#00FF87] px-4 py-2 text-sm font-semibold text-[#05070B]"
                  >
                    <RefreshCw className="h-4 w-4" />
                    Reconectar
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      setEngineChoice((prev) => (prev === 'native' ? 'hlsjs' : 'native'));
                      setReconnectToken((n) => n + 1);
                    }}
                    className="rounded-lg border border-white/15 px-4 py-2 text-sm font-medium text-white hover:bg-white/5"
                  >
                    Cambiar motor
                  </button>
                </div>
              </div>
            </div>
          )}

          {/* Technical stream overlay */}
          {showTelemetry && (
            <div className="absolute left-4 top-4 w-72 rounded-xl border border-white/10 bg-[#070B12]/90 p-4 backdrop-blur-md">
              <h3 className="font-display text-sm font-semibold text-[#00D4FF]">Información técnica del flujo</h3>
              <dl className="mt-3 grid grid-cols-2 gap-y-2 text-xs">
                <dt className="text-slate-400">Motor activo</dt>
                <dd className="text-right font-mono text-slate-100">{telemetry.engineActive}</dd>
                <dt className="text-slate-400">Formato</dt>
                <dd className="text-right font-mono uppercase text-slate-100">{telemetry.formatDetected}</dd>
                <dt className="text-slate-400">Protocolo</dt>
                <dd className="text-right font-mono uppercase text-slate-100">{telemetry.protocol}</dd>
                <dt className="text-slate-400">Resolución</dt>
                <dd className="tabular-nums text-right font-mono text-[#00FF87]">{telemetry.resolution}</dd>
                <dt className="text-slate-400">Códec video</dt>
                <dd className="text-right font-mono text-slate-100 truncate">{telemetry.codec}</dd>
                <dt className="text-slate-400">Audio</dt>
                <dd className="text-right font-mono text-slate-100 truncate">{telemetry.audioCodec}</dd>
                <dt className="text-slate-400">Búfer actual</dt>
                <dd className="tabular-nums text-right font-mono text-slate-100">{telemetry.bufferSeconds} s</dd>
                <dt className="text-slate-400">Velocidad est.</dt>
                <dd className="tabular-nums text-right font-mono text-slate-100">{telemetry.bandwidthMbps} Mbps</dd>
                <dt className="text-slate-400">Latencia inicio</dt>
                <dd className="tabular-nums text-right font-mono text-slate-100">{telemetry.latencyMs} ms</dd>
                <dt className="text-slate-400">Reintentos</dt>
                <dd className="tabular-nums text-right font-mono text-slate-100">
                  {telemetry.retriesUsed} / {bufferCfg.maxRetries}
                </dd>
                <dt className="text-slate-400">Cuadros perdidos</dt>
                <dd className="tabular-nums text-right font-mono text-slate-100">{telemetry.droppedFrames}</dd>
              </dl>
            </div>
          )}
        </div>

        {/* Controls bar */}
        <div className="border-t border-white/[0.08] bg-[#070B12]/95 px-4 py-3">
          {epgInfo.current && (
            <div className="mb-2.5 flex flex-wrap items-center justify-between gap-2 text-xs text-slate-400">
              <div className="truncate">
                <span className="font-semibold text-white">{epgInfo.current.title}</span>
                <span className="mx-1.5" aria-hidden="true">·</span>
                <span className="tabular-nums">
                  {formatTimeClock(epgInfo.current.start)}–{formatTimeClock(epgInfo.current.stop)}
                </span>
              </div>
              {epgInfo.upcoming[0] && (
                <div className="truncate text-slate-500">
                  Siguiente: {epgInfo.upcoming[0].title} ({formatTimeClock(epgInfo.upcoming[0].start)})
                </div>
              )}
            </div>
          )}

          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="flex items-center gap-2">
              <button
                type="button"
                aria-label={isPlaying ? 'Pausar' : 'Reproducir'}
                onClick={() => {
                  const v = videoRef.current;
                  if (!v) return;
                  if (v.paused) {
                    void v.play();
                    setIsPlaying(true);
                  } else {
                    v.pause();
                    setIsPlaying(false);
                  }
                }}
                className="flex h-10 w-10 items-center justify-center rounded-lg bg-[#00FF87] text-[#05070B]"
              >
                {isPlaying ? <Pause className="h-4 w-4 fill-current" /> : <Play className="ml-0.5 h-4 w-4 fill-current" />}
              </button>

              <button
                type="button"
                aria-label="Canal anterior"
                onClick={() => stepChannel(-1)}
                className="flex h-10 items-center gap-1 rounded-lg border border-white/10 bg-white/[0.03] px-2.5 text-xs text-slate-200 hover:bg-white/[0.08]"
              >
                <ChevronUp className="h-4 w-4" />
                CH-
              </button>
              <button
                type="button"
                aria-label="Canal siguiente"
                onClick={() => stepChannel(1)}
                className="flex h-10 items-center gap-1 rounded-lg border border-white/10 bg-white/[0.03] px-2.5 text-xs text-slate-200 hover:bg-white/[0.08]"
              >
                <ChevronDown className="h-4 w-4" />
                CH+
              </button>

              <button
                type="button"
                aria-label="Reconectar señal"
                onClick={() => setReconnectToken((n) => n + 1)}
                className="flex h-10 items-center gap-1.5 rounded-lg border border-white/10 bg-white/[0.03] px-3 text-xs text-slate-200 hover:bg-white/[0.08]"
              >
                <RefreshCw className="h-3.5 w-3.5" />
                <span className="hidden sm:inline">Reconectar</span>
              </button>

              <div className="ml-1 flex items-center gap-2">
                <button
                  type="button"
                  aria-label={muted ? 'Activar sonido' : 'Silenciar'}
                  onClick={() => setMuted((m) => !m)}
                  className="flex h-9 w-9 items-center justify-center rounded-lg text-slate-300 hover:bg-white/5"
                >
                  {muted || volume === 0 ? <VolumeX className="h-4 w-4" /> : <Volume2 className="h-4 w-4" />}
                </button>
                <input
                  type="range"
                  aria-label="Volumen"
                  min={0}
                  max={1}
                  step={0.05}
                  value={muted ? 0 : volume}
                  onChange={(e) => {
                    setMuted(false);
                    setVolume(Number(e.target.value));
                  }}
                  className="w-20 accent-[#00FF87]"
                />
              </div>
            </div>

            <div className="flex flex-wrap items-center gap-2 text-xs">
              <label className="flex items-center gap-1.5 text-slate-400">
                <span className="hidden sm:inline">Motor:</span>
                <select
                  value={engineChoice}
                  onChange={(e) => setEngineChoice(e.target.value as PlayerEngine)}
                  className="rounded-lg border border-white/10 bg-[#101724] px-2.5 py-2 text-xs text-slate-100"
                >
                  <option value="auto">Auto (Media3/HLS)</option>
                  <option value="hlsjs">HLS.js</option>
                  <option value="native">Nativo HTML5</option>
                  <option value="libvlc">LibVLC (Android)</option>
                </select>
              </label>

              <label className="flex items-center gap-1.5 text-slate-400">
                <span className="hidden sm:inline">Búfer:</span>
                <select
                  value={settings.buffer.profile}
                  onChange={(e) =>
                    onUpdateSettings({
                      buffer: { ...settings.buffer, profile: e.target.value as BufferProfile },
                    })
                  }
                  className="rounded-lg border border-white/10 bg-[#101724] px-2.5 py-2 text-xs text-slate-100"
                >
                  {Object.entries(BUFFER_LABELS).map(([k, v]) => (
                    <option key={k} value={k}>
                      {v}
                    </option>
                  ))}
                </select>
              </label>

              <label className="flex items-center gap-1.5 text-slate-400">
                <span className="hidden sm:inline">Aspecto:</span>
                <select
                  value={aspectMode}
                  onChange={(e) => setAspectMode(e.target.value as AspectRatioMode)}
                  className="rounded-lg border border-white/10 bg-[#101724] px-2.5 py-2 text-xs text-slate-100"
                >
                  {Object.entries(ASPECT_LABELS).map(([k, v]) => (
                    <option key={k} value={k}>
                      {v}
                    </option>
                  ))}
                </select>
              </label>

              {levels.length > 0 && (
                <select
                  aria-label="Calidad de video"
                  value={currentLevel}
                  onChange={(e) => {
                    const idx = Number(e.target.value);
                    setCurrentLevel(idx);
                    if (hlsRef.current) hlsRef.current.currentLevel = idx;
                  }}
                  className="rounded-lg border border-white/10 bg-[#101724] px-2.5 py-2 text-xs text-slate-100"
                >
                  <option value={-1}>Calidad: Auto</option>
                  {levels.map((l) => (
                    <option key={l.index} value={l.index}>
                      {l.label}
                    </option>
                  ))}
                </select>
              )}

              {audioTracks.length > 1 && (
                <select
                  aria-label="Pista de audio"
                  value={currentAudio}
                  onChange={(e) => {
                    const idx = Number(e.target.value);
                    setCurrentAudio(idx);
                    if (hlsRef.current) hlsRef.current.audioTrack = idx;
                  }}
                  className="rounded-lg border border-white/10 bg-[#101724] px-2.5 py-2 text-xs text-slate-100"
                >
                  {audioTracks.map((a) => (
                    <option key={a.index} value={a.index}>
                      Audio: {a.label}
                    </option>
                  ))}
                </select>
              )}

              {subtitleTracks.length > 0 && (
                <select
                  aria-label="Subtítulos"
                  value={currentSubtitle}
                  onChange={(e) => {
                    const idx = Number(e.target.value);
                    setCurrentSubtitle(idx);
                    if (hlsRef.current) hlsRef.current.subtitleTrack = idx;
                  }}
                  className="rounded-lg border border-white/10 bg-[#101724] px-2.5 py-2 text-xs text-slate-100"
                >
                  <option value={-1}>Subtítulos: No</option>
                  {subtitleTracks.map((s) => (
                    <option key={s.index} value={s.index}>
                      Sub: {s.label}
                    </option>
                  ))}
                </select>
              )}

              <button
                type="button"
                aria-label={isFullscreen ? 'Salir de pantalla completa' : 'Pantalla completa'}
                onClick={() => void toggleFullscreen()}
                className="flex h-9 w-9 items-center justify-center rounded-lg border border-white/10 bg-white/[0.03] text-slate-200 hover:bg-white/[0.08]"
              >
                {isFullscreen ? <Minimize2 className="h-4 w-4" /> : <Maximize2 className="h-4 w-4" />}
              </button>
            </div>
          </div>
        </div>
      </div>

      {/* Side channel list */}
      {showSidebar && (
        <aside className="hidden w-80 shrink-0 flex-col border-l border-white/[0.08] bg-[#080C13] lg:flex">
          <div className="border-b border-white/[0.08] p-3.5">
            <label htmlFor="side-channel-search" className="sr-only">
              Buscar canal en lista lateral
            </label>
            <input
              id="side-channel-search"
              type="text"
              placeholder="Buscar canal…"
              value={sideQuery}
              onChange={(e) => setSideQuery(e.target.value)}
              className="w-full rounded-lg border border-white/10 bg-[#101724] px-3 py-2 text-sm text-white placeholder:text-slate-500 focus:border-[#00D4FF] focus:outline-none"
            />
          </div>
          <div className="flex-1 overflow-y-auto p-2">
            {filteredSideChannels.map((item) => {
              const active = item.id === channel.id;
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => onSelectChannel(item)}
                  className={`mb-1 flex w-full items-center gap-3 rounded-lg px-3 py-2.5 text-left transition-colors ${
                    active
                      ? 'bg-[#00FF87]/12 text-[#00FF87] border border-[#00FF87]/30'
                      : 'text-slate-200 border border-transparent hover:bg-white/[0.04]'
                  }`}
                >
                  <span className="tabular-nums w-7 font-mono text-xs text-slate-500">
                    {String(item.number).padStart(2, '0')}
                  </span>
                  <div className="min-w-0 flex-1">
                    <div className="truncate text-sm font-medium">{item.name}</div>
                    <div className="truncate text-[11px] text-slate-500">
                      {item.group} · {item.format.toUpperCase()}
                    </div>
                  </div>
                </button>
              );
            })}
          </div>
        </aside>
      )}
    </div>
  );
}
