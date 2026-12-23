export type StreamFormat = 'hls' | 'dash' | 'mpegts' | 'rtsp' | 'mp4' | 'mkv' | 'webm' | 'unknown';
export type ContentKind = 'live' | 'movie' | 'series';
export type PlayerEngine = 'auto' | 'hlsjs' | 'native' | 'media3' | 'libvlc';
export type BufferProfile = 'fast' | 'balanced' | 'stable' | 'custom';
export type AspectRatioMode = 'contain' | 'cover' | 'fill' | '16:9' | '4:3';
export type SortMode = 'order' | 'name-asc' | 'name-desc' | 'category';

export type ViewId =
  | 'home'
  | 'live'
  | 'movies'
  | 'series'
  | 'favorites'
  | 'history'
  | 'categories'
  | 'epg'
  | 'playlists'
  | 'compatibility'
  | 'android'
  | 'settings';

export interface Channel {
  id: string;
  name: string;
  url: string;
  logo?: string;
  group: string;
  country?: string;
  kind: ContentKind;
  tvgId?: string;
  tvgName?: string;
  playlistId: string;
  format: StreamFormat;
  protocol: string;
  isDirectIp: boolean;
  number: number;
  resolutionHint?: string;
  codecHint?: string;
  audioHint?: string;
  synopsis?: string;
  year?: number;
  seasons?: number;
  episodes?: number;
  userAgent?: string;
  referrer?: string;
  hidden?: boolean;
  isDemo?: boolean;
  fallbackBackdrop?: 'sports' | 'cinema' | 'hero' | 'gradient';
}

export interface PlaylistSource {
  id: string;
  name: string;
  type: 'file' | 'url' | 'xtream' | 'direct' | 'demo';
  sourceLabel: string;
  url?: string;
  autoRefreshMinutes?: number;
  lastUpdated: number;
  channelCount: number;
  enabled: boolean;
  xtreamHost?: string;
  xtreamPort?: number;
  xtreamUser?: string;
  epgUrl?: string;
}

export interface EpgProgram {
  id: string;
  channelId: string;
  title: string;
  description: string;
  category: string;
  start: number;
  stop: number;
}

export interface BufferSettings {
  profile: BufferProfile;
  customMinBufferSec: number;
  customMaxBufferSec: number;
  customTimeoutSec: number;
  customRetries: number;
}

export interface AppSettings {
  buffer: BufferSettings;
  preferredEngine: PlayerEngine;
  autoFallbackEngine: boolean;
  hardwareAcceleration: boolean;
  lowRamMode: boolean;
  adaptiveQuality: boolean;
  autoReconnect: boolean;
  remoteFriendlyFocus: boolean;
  defaultAspectRatio: AspectRatioMode;
  useServerProxy: boolean;
  epgAutoRefreshHours: number;
}

export interface HistoryEntry {
  channelId: string;
  channelName: string;
  group: string;
  watchedAt: number;
  durationSec: number;
  kind: ContentKind;
}

export interface XtreamCredentials {
  serverUrl: string;
  port: number;
  username: string;
  password: string;
  name?: string;
}

export interface DirectStreamConfig {
  name: string;
  host: string;
  port: number;
  protocol: 'http' | 'https' | 'rtsp';
  path: string;
  format: 'hls' | 'mpegts' | 'dash' | 'rtsp' | 'mp4';
  group: string;
  kind: ContentKind;
}

export interface PlaybackTelemetry {
  engineActive: string;
  formatDetected: StreamFormat;
  protocol: string;
  resolution: string;
  codec: string;
  audioCodec: string;
  bufferSeconds: number;
  bandwidthMbps: number;
  latencyMs: number;
  droppedFrames: number;
  retriesUsed: number;
  status: 'idle' | 'connecting' | 'playing' | 'buffering' | 'reconnecting' | 'error';
  errorMessage?: string;
}

export interface DeviceCapabilityReport {
  architectureHint: string;
  hardwareConcurrency: number;
  deviceMemoryGb: number | null;
  screenResolution: string;
  maxRecommendedRes: string;
  webglSupported: boolean;
  webglRenderer: string;
  codecs: {
    name: string;
    category: 'video' | 'audio';
    mime: string;
    supported: boolean;
    note: string;
  }[];
  mseSupported: boolean;
  recommendedMode: '4K Estándar' | 'Full HD Equilibrado' | 'Compatibilidad Baja RAM';
}

export interface ExtensionComponent {
  id: string;
  name: string;
  version: string;
  repository: string;
  category: 'Motor de video' | 'Protocolo' | 'Códec' | 'Base de datos' | 'Red';
  sha256: string;
  status: 'integrado' | 'compatible' | 'opcional';
  description: string;
}
