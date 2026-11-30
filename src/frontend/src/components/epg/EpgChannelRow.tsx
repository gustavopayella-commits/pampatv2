import type { Channel } from "@/backend";
import { useChannelEpg } from "@/hooks/useQueries";
import { cn } from "@/lib/utils";
import { useNavigate } from "@tanstack/react-router";
import { ChevronRight } from "lucide-react";
import { EpgProgrammeCell } from "./EpgProgrammeCell";

interface EpgChannelRowProps {
  channel: Channel;
  index: number;
}

export function EpgChannelRow({ channel, index }: EpgChannelRowProps) {
  const navigate = useNavigate();
  const { data, isLoading } = useChannelEpg(channel.tvgId || undefined);

  const epg = data?.epg;
  const current = epg?.current;
  const next = epg?.next;

  const openChannel = () => {
    void navigate({
      to: "/watch/$channelId",
      params: { channelId: channel.id.toString() },
    });
  };

  return (
    <button
      type="button"
      onClick={openChannel}
      aria-label={`Ver ${channel.name}`}
      className={cn(
        "focus-tv group grid w-full cursor-pointer grid-cols-[minmax(0,1.1fr)_minmax(0,1.4fr)_minmax(0,1.4fr)_auto] items-center gap-4 rounded-xl border border-border bg-card px-5 py-4 text-left shadow-subtle transition-smooth hover:border-primary/50 hover:bg-card/80 md:gap-6 md:px-6 md:py-5",
      )}
      data-ocid={`epg.row.${index + 1}`}
    >
      <div className="flex min-w-0 flex-col gap-1">
        <span className="truncate font-display text-xl font-bold leading-tight tracking-tight md:text-2xl">
          {channel.name}
        </span>
        {channel.categoryName && (
          <span className="truncate text-xs font-semibold uppercase tracking-widest text-muted-foreground">
            {channel.categoryName}
          </span>
        )}
      </div>

      {isLoading ? (
        <>
          <div className="flex flex-col gap-2" aria-hidden="true">
            <div className="h-3 w-16 animate-pulse rounded bg-muted" />
            <div className="h-5 w-40 animate-pulse rounded bg-muted" />
            <div className="h-3 w-24 animate-pulse rounded bg-muted" />
          </div>
          <div className="flex flex-col gap-2" aria-hidden="true">
            <div className="h-3 w-20 animate-pulse rounded bg-muted" />
            <div className="h-5 w-40 animate-pulse rounded bg-muted" />
            <div className="h-3 w-24 animate-pulse rounded bg-muted" />
          </div>
        </>
      ) : (
        <>
          <EpgProgrammeCell programme={current} label="Ahora" highlight />
          <EpgProgrammeCell programme={next} label="A continuación" />
        </>
      )}

      <ChevronRight
        className="h-6 w-6 shrink-0 text-muted-foreground transition-smooth group-hover:translate-x-1 group-hover:text-primary"
        aria-hidden="true"
      />
    </button>
  );
}
