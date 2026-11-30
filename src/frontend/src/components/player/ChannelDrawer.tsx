import type { Channel } from "@/backend";
import { cn } from "@/lib/utils";
import { Radio, X } from "lucide-react";
import { useEffect, useRef } from "react";

interface ChannelDrawerProps {
  open: boolean;
  channels: Channel[];
  activeChannelId: string | undefined;
  onSelect: (channel: Channel) => void;
  onClose: () => void;
}

/**
 * Cajón lateral de canales para cambiar de canal sin salir del reproductor.
 * Se abre con el botón "Canales" o con ArrowLeft/Back y se cierra con Escape.
 */
export function ChannelDrawer({
  open,
  channels,
  activeChannelId,
  onSelect,
  onClose,
}: ChannelDrawerProps) {
  const panelRef = useRef<HTMLDivElement | null>(null);

  useEffect(() => {
    if (!open) return;
    const active = panelRef.current?.querySelector<HTMLElement>(
      "[data-active='true']",
    );
    active?.focus();
  }, [open]);

  if (!open) return null;

  return (
    <div className="absolute inset-0 z-40 flex justify-end">
      <button
        type="button"
        aria-label="Cerrar lista de canales"
        onClick={onClose}
        className="absolute inset-0 cursor-default bg-background/70 backdrop-blur-sm"
        data-ocid="player.drawer_backdrop"
      />
      <div
        ref={panelRef}
        className="animate-slide-in-left relative flex h-full w-full max-w-sm flex-col border-l border-border bg-popover text-popover-foreground shadow-overlay"
        aria-label="Canales"
        data-ocid="player.drawer"
      >
        <div className="flex items-center justify-between border-b border-border px-5 py-4">
          <div className="flex items-center gap-2">
            <Radio className="h-5 w-5 text-primary" aria-hidden="true" />
            <h2 className="font-display text-xl font-bold tracking-tight">
              Canales
            </h2>
            <span className="font-mono text-xs text-muted-foreground">
              {channels.length}
            </span>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="focus-tv inline-flex h-10 w-10 items-center justify-center rounded-lg text-muted-foreground transition-smooth hover:bg-secondary hover:text-foreground"
            aria-label="Cerrar"
            data-ocid="player.drawer_close_button"
          >
            <X className="h-5 w-5" aria-hidden="true" />
          </button>
        </div>

        <ul
          className="flex-1 overflow-y-auto p-3"
          data-ocid="player.drawer_list"
        >
          {channels.map((channel, index) => {
            const id = channel.id.toString();
            const isActive = id === activeChannelId;
            return (
              <li key={id}>
                <button
                  type="button"
                  onClick={() => onSelect(channel)}
                  data-active={isActive}
                  className={cn(
                    "focus-tv flex w-full items-center gap-3 rounded-lg px-3 py-3 text-left transition-smooth hover:bg-secondary",
                    isActive && "bg-secondary",
                  )}
                  data-ocid={`player.drawer_item.${index + 1}`}
                >
                  <span
                    className={cn(
                      "flex h-9 w-9 shrink-0 items-center justify-center rounded-md font-mono text-xs font-semibold",
                      isActive
                        ? "bg-primary text-primary-foreground"
                        : "bg-muted text-muted-foreground",
                    )}
                    aria-hidden="true"
                  >
                    {index + 1}
                  </span>
                  <span className="min-w-0 flex-1">
                    <span className="block truncate font-semibold">
                      {channel.name}
                    </span>
                    <span className="block truncate text-xs text-muted-foreground">
                      {channel.categoryName}
                    </span>
                  </span>
                  {isActive && (
                    <span
                      className="h-2 w-2 shrink-0 animate-live-pulse rounded-full bg-primary"
                      aria-label="Canal actual"
                    />
                  )}
                </button>
              </li>
            );
          })}
        </ul>
      </div>
    </div>
  );
}
