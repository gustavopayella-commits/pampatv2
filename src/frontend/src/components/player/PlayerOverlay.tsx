import type { Channel, EpgProgramme } from "@/backend";
import { cn } from "@/lib/utils";
import { Clock } from "lucide-react";

interface PlayerOverlayProps {
  channel: Channel;
  currentProgramme: EpgProgramme | undefined;
  nextProgramme: EpgProgramme | undefined;
  visible: boolean;
}

function formatTime(timestamp: bigint): string {
  const date = new Date(Number(timestamp / 1_000_000n));
  if (Number.isNaN(date.getTime())) return "--:--";
  return date.toLocaleTimeString("es-AR", {
    hour: "2-digit",
    minute: "2-digit",
  });
}

/**
 * Overlay inferior con nombre de canal, categoría y programa actual (EPG).
 * Se oculta tras unos segundos de inactividad y reaparece con cualquier tecla.
 */
export function PlayerOverlay({
  channel,
  currentProgramme,
  nextProgramme,
  visible,
}: PlayerOverlayProps) {
  return (
    <div
      className={cn(
        "pointer-events-none absolute inset-x-0 bottom-0 bg-gradient-to-t from-background via-background/80 to-transparent px-6 pb-6 pt-20 transition-opacity duration-500 md:px-10 md:pb-8",
        visible ? "opacity-100" : "opacity-0",
      )}
      aria-hidden={!visible}
      data-ocid="player.overlay"
    >
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div className="min-w-0">
          <p className="text-sm font-semibold uppercase tracking-widest text-primary">
            Ahora
          </p>
          <h1 className="mt-1 truncate font-display text-3xl font-bold tracking-tight text-foreground md:text-5xl">
            {channel.name}
          </h1>
          <p className="mt-1 text-sm text-muted-foreground md:text-base">
            {channel.categoryName}
          </p>
        </div>

        {currentProgramme && (
          <div className="min-w-0 max-w-md text-right">
            <p className="flex items-center justify-end gap-2 font-mono text-xs text-muted-foreground">
              <Clock className="h-3.5 w-3.5" aria-hidden="true" />
              {formatTime(currentProgramme.start)} –{" "}
              {formatTime(currentProgramme.stop)}
            </p>
            <p className="mt-1 truncate text-base font-semibold text-foreground md:text-lg">
              {currentProgramme.title}
            </p>
            {nextProgramme && (
              <p className="mt-0.5 truncate text-xs text-muted-foreground">
                A continuación: {nextProgramme.title}
              </p>
            )}
          </div>
        )}
      </div>
    </div>
  );
}
