import {
  type PlayerState,
  engineLabel,
  usePlayerEngine,
} from "@/hooks/usePlayerEngine";
import { cn } from "@/lib/utils";
import { Capacitor, registerPlugin } from "@capacitor/core";
import { Loader2, Play, RotateCcw, Tv } from "lucide-react";
import type { ReactNode } from "react";

interface VlcPlayerPlugin {
  open(options: {
    url: string;
    title?: string;
    userAgent?: string;
    referrer?: string;
  }): Promise<void>;
}

const VlcPlayer = registerPlugin<VlcPlayerPlugin>("VlcPlayer");

interface PlayerProps {
  url: string | undefined;
  headers?: { userAgent?: string; referrer?: string };
  title?: string;
  className?: string;
  /** Contenido superpuesto sobre el video (overlays de la página). */
  children?: ReactNode;
}

/**
 * Reproductor reutilizable: video nativo + respaldo hls.js con reintento
 * automático de la misma URL. Expone el motor activo y el aviso de reintento.
 */
export function Player({
  url,
  headers,
  title,
  className,
  children,
}: PlayerProps) {
  const { videoRef, state, retry, onPlaying, onPause } = usePlayerEngine(
    url,
    headers,
  );

  return (
    <div
      className={cn(
        "relative aspect-video w-full overflow-hidden rounded-xl border border-border bg-black shadow-elevated",
        className,
      )}
      data-ocid="player.panel"
    >
      <video
        ref={videoRef}
        className="h-full w-full bg-black object-contain"
        controls
        playsInline
        autoPlay
        onPlaying={onPlaying}
        onPause={onPause}
        aria-label={title ? `Reproduciendo ${title}` : "Reproductor de video"}
        data-ocid="player.video"
      >
        <track kind="captions" />
      </video>

      <EngineBadge state={state} />

      {Capacitor.isNativePlatform() && url && (
        <button
          type="button"
          onClick={() =>
            void VlcPlayer.open({
              url,
              title,
              userAgent: headers?.userAgent,
              referrer: headers?.referrer,
            }).catch((error: unknown) => {
              console.error("No se pudo iniciar VLC:", error);
            })
          }
          className="absolute right-3 bottom-3 z-20 inline-flex h-11 items-center gap-2 rounded-full bg-orange-600 px-4 text-sm font-bold text-white shadow-lg transition hover:bg-orange-500 focus:outline-none focus:ring-2 focus:ring-white"
          aria-label="Abrir con reproductor VLC"
          data-ocid="player.vlc_button"
        >
          <Play className="h-4 w-4 fill-current" aria-hidden="true" />
          VLC Todo Terreno
        </button>
      )}

      {state.retrying && (
        <div
          className="absolute inset-x-0 top-0 flex items-center justify-center gap-2 bg-warning/95 px-4 py-2 text-sm font-semibold text-warning-foreground"
          data-ocid="player.retry_notice"
        >
          <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
          Reintentando con el motor de respaldo…
        </div>
      )}

      {state.error && (
        <div
          className="absolute inset-0 flex flex-col items-center justify-center gap-4 bg-background/90 p-8 text-center"
          data-ocid="player.error_state"
        >
          <Tv className="h-10 w-10 text-muted-foreground" aria-hidden="true" />
          <p className="max-w-md text-lg text-foreground">{state.error}</p>
          <button
            type="button"
            onClick={retry}
            className="focus-tv inline-flex h-12 items-center gap-2 rounded-lg bg-primary px-6 font-semibold text-primary-foreground transition-smooth hover:brightness-110"
            data-ocid="player.retry_button"
          >
            <RotateCcw className="h-4 w-4" aria-hidden="true" />
            Reintentar
          </button>
        </div>
      )}

      {children}
    </div>
  );
}

function EngineBadge({ state }: { state: PlayerState }) {
  const isBackup = state.engine === "hlsjs";
  return (
    <div
      className={cn(
        "absolute right-3 top-3 flex items-center gap-2 rounded-full px-3 py-1 font-mono text-xs font-semibold uppercase tracking-wider",
        isBackup
          ? "bg-warning/90 text-warning-foreground"
          : "bg-success/90 text-success-foreground",
      )}
      data-ocid="player.engine_badge"
    >
      <span
        className={cn(
          "h-2 w-2 rounded-full",
          state.playing ? "animate-live-pulse bg-current" : "bg-current/50",
        )}
        aria-hidden="true"
      />
      Motor: {engineLabel(state.engine)}
    </div>
  );
}
