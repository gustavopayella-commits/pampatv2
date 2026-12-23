import type { DeviceCapabilityReport } from '../types/iptv';

/**
 * Computes a real SHA-256 hex digest using the Web Crypto API.
 */
export async function computeSha256Hex(data: ArrayBuffer | string): Promise<string> {
  const bytes =
    typeof data === 'string' ? new TextEncoder().encode(data) : new Uint8Array(data);
  const digest = await crypto.subtle.digest('SHA-256', bytes);
  return Array.from(new Uint8Array(digest))
    .map((b) => b.toString(16).padStart(2, '0'))
    .join('');
}

/**
 * Probes the real browser/device media capabilities, memory, resolution, and WebGL renderer.
 */
export function detectDeviceCapabilities(): DeviceCapabilityReport {
  const nav = navigator as Navigator & { deviceMemory?: number };
  const ua = navigator.userAgent || '';

  let architectureHint = 'Desconocida';
  if (/aarch64|arm64/i.test(ua)) architectureHint = 'ARM64 (arm64-v8a)';
  else if (/armv7|arm/i.test(ua)) architectureHint = 'ARM 32-bit (armeabi-v7a)';
  else if (/x86_64|win64|wow64|macintel/i.test(ua)) architectureHint = 'x86_64 (64-bit)';
  else if (/x86|i686/i.test(ua)) architectureHint = 'x86 (32-bit)';

  const hardwareConcurrency = nav.hardwareConcurrency || 4;
  const deviceMemoryGb = typeof nav.deviceMemory === 'number' ? nav.deviceMemory : null;
  const screenResolution = `${window.screen.width}×${window.screen.height}`;
  const maxRecommendedRes =
    window.screen.width >= 3840
      ? '4K UHD (2160p)'
      : window.screen.width >= 1920
        ? 'Full HD (1080p)'
        : 'HD Ready (720p)';

  let webglSupported = false;
  let webglRenderer = 'No disponible';
  try {
    const canvas = document.createElement('canvas');
    const gl = canvas.getContext('webgl2') || canvas.getContext('webgl');
    if (gl) {
      webglSupported = true;
      const debugInfo = gl.getExtension('WEBGL_debug_renderer_info');
      webglRenderer = debugInfo
        ? String(gl.getParameter(debugInfo.UNMASKED_RENDERER_WEBGL))
        : String(gl.getParameter(gl.RENDERER));
    }
  } catch {
    webglSupported = false;
  }

  const probe = document.createElement('video');
  const mseSupported = typeof window !== 'undefined' && 'MediaSource' in window;

  const checkMime = (mime: string): boolean => {
    try {
      if (probe.canPlayType(mime) !== '') return true;
      if (mseSupported && window.MediaSource.isTypeSupported(mime)) return true;
      return false;
    } catch {
      return false;
    }
  };

  const codecs: DeviceCapabilityReport['codecs'] = [
    {
      name: 'H.264 / AVC',
      category: 'video',
      mime: 'video/mp4; codecs="avc1.42E01E"',
      supported: checkMime('video/mp4; codecs="avc1.42E01E"'),
      note: 'Universal en Android TV, TV Box y navegadores',
    },
    {
      name: 'H.265 / HEVC',
      category: 'video',
      mime: 'video/mp4; codecs="hvc1.1.6.L93.B0"',
      supported: checkMime('video/mp4; codecs="hvc1.1.6.L93.B0"') || checkMime('video/mp4; codecs="hev1.1.6.L93.B0"'),
      note: 'Recomendado para 4K; en web depende del SO/GPU',
    },
    {
      name: 'VP9',
      category: 'video',
      mime: 'video/webm; codecs="vp9"',
      supported: checkMime('video/webm; codecs="vp9"'),
      note: 'Acelerado por hardware en la mayoría de TV Box modernos',
    },
    {
      name: 'AV1',
      category: 'video',
      mime: 'video/mp4; codecs="av01.0.05M.08"',
      supported: checkMime('video/mp4; codecs="av01.0.05M.08"'),
      note: 'Códec de última generación para baja tasa de bits',
    },
    {
      name: 'AAC (LC/HE)',
      category: 'audio',
      mime: 'audio/mp4; codecs="mp4a.40.2"',
      supported: checkMime('audio/mp4; codecs="mp4a.40.2"'),
      note: 'Audio estándar en IPTV HLS y MPEG-TS',
    },
    {
      name: 'MP3',
      category: 'audio',
      mime: 'audio/mpeg',
      supported: checkMime('audio/mpeg'),
      note: 'Compatible universalmente',
    },
    {
      name: 'Opus',
      category: 'audio',
      mime: 'audio/webm; codecs="opus"',
      supported: checkMime('audio/webm; codecs="opus"'),
      note: 'Audio de baja latencia',
    },
    {
      name: 'AC3 / Dolby Digital',
      category: 'audio',
      mime: 'audio/mp4; codecs="ac-3"',
      supported: checkMime('audio/mp4; codecs="ac-3"'),
      note: 'En Android APK se soporta mediante LibVLC fallback',
    },
  ];

  const isLowRam = (deviceMemoryGb !== null && deviceMemoryGb <= 2) || hardwareConcurrency <= 2;
  const recommendedMode: DeviceCapabilityReport['recommendedMode'] = isLowRam
    ? 'Compatibilidad Baja RAM'
    : window.screen.width >= 2560
      ? '4K Estándar'
      : 'Full HD Equilibrado';

  return {
    architectureHint,
    hardwareConcurrency,
    deviceMemoryGb,
    screenResolution,
    maxRecommendedRes,
    webglSupported,
    webglRenderer,
    codecs,
    mseSupported,
    recommendedMode,
  };
}
