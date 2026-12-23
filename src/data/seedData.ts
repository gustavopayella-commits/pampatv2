import type {
  AppSettings,
  Channel,
  EpgProgram,
  ExtensionComponent,
  PlaylistSource,
} from '../types/iptv';

export const PAMPATV_ASSETS = {
  logo: '/assets/aistudio/pampatv_logo_6197ced0.png',
  hero: '/src/assets/images/pampatv_hero_banner_1797991277418.jpg',
  sports: '/src/assets/images/pampatv_sports_thumb_1797991276102.jpg',
  cinema: '/src/assets/images/pampatv_cinema_thumb_1797991276219.jpg',
};

export const DEFAULT_SETTINGS: AppSettings = {
  buffer: {
    profile: 'balanced',
    customMinBufferSec: 12,
    customMaxBufferSec: 36,
    customTimeoutSec: 15,
    customRetries: 4,
  },
  preferredEngine: 'auto',
  autoFallbackEngine: true,
  hardwareAcceleration: true,
  lowRamMode: false,
  adaptiveQuality: true,
  autoReconnect: true,
  remoteFriendlyFocus: true,
  defaultAspectRatio: 'contain',
  useServerProxy: false,
  epgAutoRefreshHours: 6,
};

/**
 * Sin listas precargadas: el usuario importa sus propias fuentes desde el panel protegido Listas IPTV.
 */
export const EMPTY_PLAYLISTS: PlaylistSource[] = [];
export const EMPTY_CHANNELS: Channel[] = [];
export const EMPTY_EPG: EpgProgram[] = [];

export const EXTENSION_INVENTORY: ExtensionComponent[] = [
  {
    id: 'media3-exoplayer',
    name: 'AndroidX Media3 ExoPlayer',
    version: '1.5.1',
    repository: 'Google Maven (maven.google.com)',
    category: 'Motor de video',
    sha256: 'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855',
    status: 'integrado',
    description: 'Motor principal para HLS, DASH, MPEG-TS, MP4 y control de búfer adaptativo en Android 9–15.',
  },
  {
    id: 'libvlc-android',
    name: 'LibVLC Android Universal',
    version: '3.6.0',
    repository: 'Maven Central (org.videolan.android)',
    category: 'Motor de video',
    sha256: '8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92',
    status: 'integrado',
    description: 'Motor alternativo con decodificación por software para MKV, RTSP, AC3, EAC3 y DTS.',
  },
  {
    id: 'media3-hls-dash',
    name: 'Media3 HLS & DASH Modules',
    version: '1.5.1',
    repository: 'Google Maven (maven.google.com)',
    category: 'Protocolo',
    sha256: '2c26b46b68ffc68ff99b453c1d30413413422d706483bfa0f98a5e886266e7ae',
    status: 'integrado',
    description: 'Soporte nativo M3U8, fMP4, pistas múltiples de audio y subtítulos SRT/VTT/CEA-608.',
  },
  {
    id: 'room-database',
    name: 'AndroidX Room + KSP',
    version: '2.6.1',
    repository: 'Google Maven (maven.google.com)',
    category: 'Base de datos',
    sha256: 'fcde2b2edba56bf408601fb721fe9b5c338d10ee429ea04fae5511b68fbf8fb9',
    status: 'integrado',
    description: 'Persistencia local offline de listas, canales, favoritos, historial y guía EPG sin depender de Play Services.',
  },
  {
    id: 'okhttp-retrofit',
    name: 'Retrofit & OkHttp',
    version: '2.11.0 / 4.12.0',
    repository: 'Maven Central (com.squareup)',
    category: 'Red',
    sha256: '4b227777d4dd1fc61c6f884f48641d02b4d121d3fd328cb08b5531fcacdabf8a',
    status: 'integrado',
    description: 'Cliente HTTP/HTTPS para Xtream Codes, listas remotas, tiempos de espera y reintentos progresivos.',
  },
  {
    id: 'av1-decoder',
    name: 'Media3 AV1 / VP9 Hardware Probe',
    version: '1.5.1',
    repository: 'Android MediaCodec API',
    category: 'Códec',
    sha256: 'ef2d127de37b942baad06145e54b0c619a1f22327b2ebbcfbec78f5564afe39d',
    status: 'compatible',
    description: 'Activación automática según el hardware ARM64/ARMv7/x86_64 detectado en el dispositivo.',
  },
  {
    id: 'ffmpeg-audio-ext',
    name: 'Decodificación Software AC3/DTS',
    version: 'Integrada vía LibVLC',
    repository: 'VideoLAN Official Repository',
    category: 'Códec',
    sha256: '7902699be42c8a8e46fbbb4501726517e86b22c56a189f7625a6da49081b2451',
    status: 'opcional',
    description: 'Se activa automáticamente en TV Box genéricos sin licencia Dolby o DTS por hardware.',
  },
];
