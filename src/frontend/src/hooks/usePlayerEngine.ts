import Hls from "hls.js";
import { useCallback, useEffect, useRef, useState } from "react";

export type PlayerEngine = "native" | "hlsjs";

export interface PlayerHeaders {
  userAgent?: string;
  referrer?: string;
}

export interface PlayerState {
  engine: PlayerEngine;
  retrying: boolean;
  error: string | null;
  playing: boolean;
}

const ENGINE_LABEL: Record<PlayerEngine, string> = {
  native: "nativo",
  hlsjs: "HLS.js",
};

export function engineLabel(engine: PlayerEngine): string {
  return ENGINE_LABEL[engine];
}

function canPlayNativeHls(video: HTMLVideoElement): boolean {
  return (
    video.canPlayType("application/vnd.apple.mpegurl") !== "" ||
    video.canPlayType("application/x-mpegURL") !== ""
  );
}

function isHlsUrl(url: string): boolean {
  return /\.m3u8(?:$|[?#])/i.test(url);
}

/**
 * Reproductor web: HLS nativo cuando está disponible y hls.js como respaldo.
 * No intenta establecer User-Agent ni Referer desde JavaScript: los navegadores
 * bloquean esas cabeceras por seguridad. Para streams MPEG-TS directos se
 * intenta reproducción nativa; en Android, usar el botón VLC de Player.tsx.
 */
export function usePlayerEngine(
  url: string | undefined,
  _headers: PlayerHeaders | undefined,
) {
  const videoRef = useRef<HTMLVideoElement | null>(null);
  const hlsRef = useRef<Hls | null>(null);
  const fallbackTriedRef = useRef(false);
  const retryTimerRef = useRef<number | null>(null);
  const [engine, setEngine] = useState<PlayerEngine>("native");
  const [retrying, setRetrying] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [playing, setPlaying] = useState(false);

  const teardown = useCallback(() => {
    if (retryTimerRef.current !== null) {
      window.clearTimeout(retryTimerRef.current);
      retryTimerRef.current = null;
    }
    if (hlsRef.current) {
      hlsRef.current.destroy();
      hlsRef.current = null;
    }
    const video = videoRef.current;
    if (video) {
      video.pause();
      video.removeAttribute("src");
      video.load();
    }
  }, []);

  const start = useCallback(
    (preferredEngine?: PlayerEngine) => {
      const video = videoRef.current;
      if (!video || !url) return;

      teardown();
      setError(null);
      setPlaying(false);
      setRetrying(false);

      const hlsUrl = isHlsUrl(url);
      const nativeHls = canPlayNativeHls(video);
      const useHlsJs =
        hlsUrl &&
        Hls.isSupported() &&
        (preferredEngine === "hlsjs" || (!nativeHls && preferredEngine !== "native"));
      const useNative = !useHlsJs;
      setEngine(useHlsJs ? "hlsjs" : "native");

      const fail = () => {
        if (
          hlsUrl &&
          !fallbackTriedRef.current &&
          ((useHlsJs && nativeHls) || (!useHlsJs && Hls.isSupported()))
        ) {
          fallbackTriedRef.current = true;
          setRetrying(true);
          retryTimerRef.current = window.setTimeout(() => {
            setRetrying(false);
            start(useHlsJs ? "native" : "hlsjs");
          }, 500);
          return;
        }
        setRetrying(false);
        setError(
          hlsUrl
            ? "No se pudo reproducir este HLS. Verificá que la URL .m3u8 esté activa y que el servidor permita CORS."
            : "El navegador no puede reproducir este formato. En Android, probá el botón VLC; los enlaces .ts directos no siempre son compatibles con el reproductor web.",
        );
      };

      if (useHlsJs) {
        const hls = new Hls({
          enableWorker: true,
          lowLatencyMode: false,
          backBufferLength: 30,
          maxBufferLength: 30,
          maxMaxBufferLength: 60,
          manifestLoadingTimeOut: 20000,
          levelLoadingTimeOut: 20000,
          fragLoadingTimeOut: 30000,
        });
        hlsRef.current = hls;
        hls.on(Hls.Events.ERROR, (_event, data) => {
          if (data.fatal) fail();
        });
        hls.on(Hls.Events.MANIFEST_PARSED, () => {
          void video.play().catch(() => {
            // Algunos TV y navegadores requieren que el usuario pulse Play.
          });
        });
        hls.loadSource(url);
        hls.attachMedia(video);
        return;
      }

      if (useNative) {
        video.src = url;
        video.addEventListener("error", fail, { once: true });
        void video.play().catch(() => {
          // El autoplay puede estar bloqueado; los controles quedan disponibles.
        });
      }
    },
    [url, teardown],
  );

  useEffect(() => {
    fallbackTriedRef.current = false;
    if (url) start();
    return teardown;
  }, [url, start, teardown]);

  const retry = useCallback(() => {
    fallbackTriedRef.current = false;
    start();
  }, [start]);

  const onPlaying = useCallback(() => setPlaying(true), []);
  const onPause = useCallback(() => setPlaying(false), []);

  return {
    videoRef,
    state: { engine, retrying, error, playing } satisfies PlayerState,
    retry,
    onPlaying,
    onPause,
  };
}
