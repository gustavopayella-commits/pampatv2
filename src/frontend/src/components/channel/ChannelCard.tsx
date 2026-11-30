import type { Channel } from "@/backend";
import { cn } from "@/lib/utils";
import { useFavoritesStore } from "@/store/favorites";
import { Link } from "@tanstack/react-router";
import { Star, Tv } from "lucide-react";
import { useState } from "react";

interface ChannelCardProps {
  channel: Channel;
  /** Posición 1-based para marcadores deterministas. */
  index: number;
}

/**
 * Tarjeta de canal estilo mosaico de broadcast: logo 16:9, nombre grande,
 * categoría y estrella de favorito. Toda la tarjeta es un enlace al reproductor;
 * la estrella es un botón independiente que no dispara la navegación.
 */
export function ChannelCard({ channel, index }: ChannelCardProps) {
  const isFavorite = useFavoritesStore((state) =>
    state.ids.includes(channel.id.toString()),
  );
  const toggle = useFavoritesStore((state) => state.toggle);
  const [logoFailed, setLogoFailed] = useState(false);

  const showLogo = channel.logo.trim().length > 0 && !logoFailed;

  return (
    <div className="group relative">
      <Link
        to="/watch/$channelId"
        params={{ channelId: channel.id.toString() }}
        className="focus-tv flex h-full flex-col overflow-hidden rounded-xl border border-border bg-card shadow-subtle transition-smooth hover:-translate-y-0.5 hover:border-primary/60 hover:shadow-elevated"
        data-ocid={`channel.card.${index}`}
      >
        <div className="relative flex aspect-video items-center justify-center overflow-hidden bg-muted">
          {showLogo ? (
            <img
              src={channel.logo}
              alt={`Logo de ${channel.name}`}
              loading="lazy"
              className="h-full w-full object-contain p-4"
              onError={() => setLogoFailed(true)}
            />
          ) : (
            <div
              className="flex flex-col items-center gap-2 text-muted-foreground"
              aria-hidden="true"
            >
              <Tv className="h-10 w-10" />
              <span className="font-mono text-xs uppercase tracking-widest">
                Sin logo
              </span>
            </div>
          )}
          <span className="absolute left-3 top-3 inline-flex items-center gap-1.5 rounded-full bg-background/80 px-2.5 py-1 font-mono text-[11px] font-medium uppercase tracking-wider text-foreground backdrop-blur">
            <span className="h-1.5 w-1.5 rounded-full bg-primary animate-live-pulse" />
            En vivo
          </span>
        </div>

        <div className="flex min-w-0 flex-1 flex-col gap-1 p-4">
          <h3 className="truncate font-display text-xl font-bold tracking-tight text-foreground">
            {channel.name}
          </h3>
          <p className="truncate text-sm text-muted-foreground">
            {channel.categoryName || "Sin categoría"}
          </p>
        </div>
      </Link>

      <button
        type="button"
        onClick={() => toggle(channel.id.toString())}
        aria-pressed={isFavorite}
        aria-label={
          isFavorite
            ? `Quitar ${channel.name} de favoritos`
            : `Agregar ${channel.name} a favoritos`
        }
        className={cn(
          "focus-tv absolute right-3 top-3 z-10 flex h-11 w-11 items-center justify-center rounded-full border transition-smooth",
          isFavorite
            ? "border-primary bg-primary text-primary-foreground"
            : "border-border bg-background/80 text-muted-foreground backdrop-blur hover:text-foreground",
        )}
        data-ocid={`channel.favorite_button.${index}`}
      >
        <Star
          className={cn("h-5 w-5", isFavorite && "fill-current")}
          aria-hidden="true"
        />
      </button>
    </div>
  );
}
