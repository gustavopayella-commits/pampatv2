import type { Channel } from "@/backend";
import { Player } from "@/components/Player";
import { ChannelDrawer } from "@/components/player/ChannelDrawer";
import { PlayerOverlay } from "@/components/player/PlayerOverlay";
import { useChannel, useChannelEpg, useChannels } from "@/hooks/useQueries";
import { cn } from "@/lib/utils";
import { useNavigate, useParams } from "@tanstack/react-router";
import { ArrowLeft, ListVideo, Loader2 } from "lucide-react";
import { useCallback, useEffect, useRef, useState } from "react";

const OVERLAY_TIMEOUT = 4000;

export default function PlayerPage() {
  const { channelId } = useParams({ from: "/watch/$channelId" });
  const navigate = useNavigate();

  const numericId = Number(channelId);
  const validId = Number.isFinite(numericId) ? BigInt(numericId) : undefined;

  const { data: channel, isLoading: channelLoading } = useChannel(validId);
  const { data: channels } = useChannels();
  const { data: epgResult } = useChannelEpg(channel?.tvgId || undefined);

  const [drawerOpen, setDrawerOpen] = useState(false);
  const [overlayVisible, setOverlayVisible] = useState(true);
  const hideTimer = useRef<number | null>(null);

  const goHome = useCallback(() => {
    void navigate({ to: "/" });
  }, [navigate]);

  const revealOverlay = useCallback(() => {
    setOverlayVisible(true);
    if (hideTimer.current) window.clearTimeout(hideTimer.current);
    hideTimer.current = window.setTimeout(() => {
      setOverlayVisible(false);
    }, OVERLAY_TIMEOUT);
  }, []);

  // Reinicia el temporizador de auto-ocultado del overlay.
  useEffect(() => {
    revealOverlay();
    return () => {
      if (hideTimer.current) window.clearTimeout(hideTimer.current);
    };
  }, [revealOverlay]);

  // Teclado: cualquier tecla muestra el overlay; ArrowLeft/Back abre el cajón;
  // Escape cierra el cajón o vuelve a la grilla.
  useEffect(() => {
    const onKeyDown = (event: KeyboardEvent) => {
      revealOverlay();
      if (event.key === "Escape") {
        if (drawerOpen) {
          setDrawerOpen(false);
        } else {
          goHome();
        }
        return;
      }
      if (
        (event.key === "ArrowLeft" || event.key === "GoBack") &&
        !drawerOpen
      ) {
        event.preventDefault();
        setDrawerOpen(true);
      }
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [drawerOpen, goHome, revealOverlay]);

  const handleSelect = useCallback(
    (next: Channel) => {
      setDrawerOpen(false);
      void navigate({
        to: "/watch/$channelId",
        params: { channelId: next.id.toString() },
      });
    },
    [navigate],
  );

  const epg = epgResult?.epg;
  const currentProgramme = epg?.current;
  const nextProgramme = epg?.next;

  return (
    <div
      className="relative flex min-h-screen flex-col bg-background text-foreground"
      onPointerMove={revealOverlay}
      data-ocid="player.page"
    >
      <div className="relative flex-1">
        {channelLoading && (
          <div
            className="flex min-h-screen flex-col items-center justify-center gap-4 text-muted-foreground"
            data-ocid="player.loading_state"
          >
            <Loader2
              className="h-10 w-10 animate-spin text-primary"
              aria-hidden="true"
            />
            <p className="text-lg">Cargando canal…</p>
          </div>
        )}

        {!channelLoading && !channel && (
          <div
            className="flex min-h-screen flex-col items-center justify-center gap-5 p-8 text-center"
            data-ocid="player.error_state"
          >
            <ListVideo
              className="h-12 w-12 text-muted-foreground"
              aria-hidden="true"
            />
            <p className="max-w-md text-lg text-foreground">
              No encontramos este canal. Puede que la lista se haya actualizado.
            </p>
            <button
              type="button"
              onClick={goHome}
              className="focus-tv inline-flex h-12 items-center gap-2 rounded-lg bg-primary px-6 font-semibold text-primary-foreground transition-smooth hover:brightness-110"
              data-ocid="player.back_button"
            >
              <ArrowLeft className="h-4 w-4" aria-hidden="true" />
              Volver a la grilla
            </button>
          </div>
        )}

        {channel && (
          <Player
            url={channel.url}
            headers={{
              userAgent: channel.headers.userAgent || undefined,
              referrer: channel.headers.referrer || undefined,
            }}
            title={channel.name}
            className="aspect-auto h-screen min-h-screen w-full rounded-none border-0 shadow-none"
          >
            <PlayerOverlay
              channel={channel}
              currentProgramme={currentProgramme}
              nextProgramme={nextProgramme}
              visible={overlayVisible}
            />

            <div
              className={cn(
                "absolute inset-x-0 top-0 flex items-center justify-between gap-3 bg-gradient-to-b from-background via-background/70 to-transparent px-6 pb-16 pt-5 transition-opacity duration-500 md:px-10",
                overlayVisible ? "opacity-100" : "opacity-0",
              )}
              aria-hidden={!overlayVisible}
            >
              <button
                type="button"
                onClick={goHome}
                className="focus-tv inline-flex h-12 items-center gap-2 rounded-lg bg-secondary/90 px-4 font-semibold text-secondary-foreground backdrop-blur transition-smooth hover:bg-secondary"
                data-ocid="player.back_button"
              >
                <ArrowLeft className="h-5 w-5" aria-hidden="true" />
                Grilla
              </button>

              <button
                type="button"
                onClick={() => setDrawerOpen(true)}
                className="focus-tv inline-flex h-12 items-center gap-2 rounded-lg bg-primary px-5 font-semibold text-primary-foreground transition-smooth hover:brightness-110"
                data-ocid="player.open_drawer_button"
              >
                <ListVideo className="h-5 w-5" aria-hidden="true" />
                Canales
              </button>
            </div>
          </Player>
        )}

        <ChannelDrawer
          open={drawerOpen}
          channels={channels ?? []}
          activeChannelId={channel?.id.toString()}
          onSelect={handleSelect}
          onClose={() => setDrawerOpen(false)}
        />
      </div>
    </div>
  );
}
