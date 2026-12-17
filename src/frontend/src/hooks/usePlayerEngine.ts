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
  hlsjs: "respaldo",
};

export function engineLabel(engine: PlayerEngine): string {
  return ENGINE_LABEL[engine];
}

function canPlayNativeHls(video: HTMLVideoElement): boolean {
  return video.canPlayType("application/vnd.apple.mpegurl") !== "";
}

/**
 * Motor de reproducción compartido.
 *
 * - HLS nativo cuando el navegador lo soporta (Safari, TV Box modernos).
 * - hls.js como respaldo (o como principal si no hay HLS nativo).
 * - Ante un error fatal del motor activo reintenta automáticamente la MISMA URL
 *   con el otro motor, sin intervención del usuario.
 * - Cabeceras del canal: hls.js las aplica vía xhrSetup/fetchSetup. El
 *   navegador NO permite fijar User-Agent en la reproducción nativa (ni en
 *   <video> ni en fetch de media), así que en modo nativo solo se puede
 *   intentar; si el servidor exige cabeceras, el respaldo hls.js las envía.
 * - URLs directas IP:puerto y .ts se intentan tal cual y se cae al otro motor
 *   si fallan.
 */
export function usePlayerEngine(
  url: string | undefined,
  headers: PlayerHeaders | undefined,
) {
  const videoRef = useRef<HTMLVideoElement | null>(null);
  const hlsRef = useRef<Hls | null>(null);
  const [engine, setEngine] = useState<PlayerEngine>("native");
  const [retrying, setRetrying] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [playing, setPlaying] = useState(false);

  const userAgent = headers?.userAgent ?? "";
  const referrer = headers?.referrer ?? "";

  const teardown = useCallback(() => {
    if (hlsRef.current) {
      hlsRef.current.destroy();
      hlsRef.current = null;
    }
    const video = videoRef.current;
    if (video) {
      video.removeAttribute("src");
      video.load();
    }
  }, []);

  const start = useCallback(
    (activeEngine: PlayerEngine) => {
      const video = videoRef.current;
      if (!video || !url) return;
      teardown();
      setError(null);
      setPlaying(false);
      setEngine(activeEngine);

      const fail = () => {
        // Reintento automático con el otro motor, misma URL.
        const other: PlayerEngine =
          activeEngine === "native" ? "hlsjs" : "native";
        if (other === "hlsjs" && !Hls.isSupported()) {
          setError("No se pudo reproducir este canal en este dispositivo.");
          setRetrying(false);
          return;
        }
        setRetrying(true);
        window.setTimeout(() => {
          setRetrying(false);
          start(other);
        }, 900);
      };

      if (activeEngine === "native") {
        if (!canPlayNativeHls(video)) {
          fail();
          return;
        }
        video.src = url;
        video.addEventListener("error", fail, { once: true });
        void video.play().catch(() => {
          /* autoplay bloqueado: el usuario puede tocar play */
        });
        return;
      }

      if (!Hls.isSupported()) {
        fail();
        return;
      }

      const hls = new Hls({
        enableWorker: true,
        lowLatencyMode: true,
        xhrSetup: (xhr) => {
          if (userAgent) xhr.setRequestHeader("User-Agent", userAgent);
          if (referrer) xhr.setRequestHeader("Referer", referrer);
        },
        fetchSetup: (context, initParams) => {
          const params = initParams as RequestInit;
          const merged = new Headers(params.headers);
          if (userAgent) merged.set("User-Agent", userAgent);
          if (referrer) merged.set("Referer", referrer);
          return new Request(context.url, { ...params, headers: merged });
        },
      });
      hlsRef.current = hls;
      hls.on(Hls.Events.ERROR, (_event, data) => {
        if (data.fatal) fail();
      });
      hls.loadSource(url);
      hls.attachMedia(video);
      hls.on(Hls.Events.MANIFEST_PARSED, () => {
        void video.play().catch(() => {
          /* autoplay bloqueado */
        });
      });
    },
    [url, userAgent, referrer, teardown],
  );

  useEffect(() => {
    if (!url) return;
    const video = videoRef.current;
    const preferred: PlayerEngine =
      video && canPlayNativeHls(video) ? "native" : "hlsjs";
    start(preferred);
    return () => {
      teardown();
    };
  }, [url, start, teardown]);

  const retry = useCallback(() => {
    if (!url) return;
    const video = videoRef.current;
    const preferred: PlayerEngine =
      video && canPlayNativeHls(video) ? "native" : "hlsjs";
    start(preferred);
  }, [url, start]);

  const onPlaying = useCallback(() => setPlaying(true), []);
  const onPause = useCallback(() => setPlaying(false), []);

  const state: PlayerState = { engine, retrying, error, playing };
  return {
    videoRef,
    state,
    retry,
    onPlaying,
    onPause,
  };
}
