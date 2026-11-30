import { Layout } from "@/components/Layout";
import { EpgChannelRow } from "@/components/epg/EpgChannelRow";
import { EpgNoGuideNotice } from "@/components/epg/EpgNoGuideNotice";
import { useChannels, useEpgStatus } from "@/hooks/useQueries";
import { formatDateTime } from "@/lib/time";
import { Link } from "@tanstack/react-router";
import { AlertTriangle, Tv } from "lucide-react";

const SKELETON_IDS = Array.from({ length: 6 }, (_, i) => `epg-skeleton-${i}`);

function EpgHeader({ subtitle }: { subtitle?: string }) {
  return (
    <div className="mb-8 flex flex-col gap-2 md:mb-10">
      <h1 className="font-display text-3xl font-bold tracking-tight md:text-4xl">
        Guía de programación
      </h1>
      {subtitle && (
        <p className="font-mono text-sm text-muted-foreground">{subtitle}</p>
      )}
    </div>
  );
}

function EpgLoading() {
  return (
    <div className="flex flex-col gap-4" data-ocid="epg.loading_state">
      {SKELETON_IDS.map((id) => (
        <div
          key={id}
          className="grid grid-cols-[minmax(0,1.1fr)_minmax(0,1.4fr)_minmax(0,1.4fr)_auto] items-center gap-4 rounded-xl border border-border bg-card px-5 py-5 md:gap-6 md:px-6"
          aria-hidden="true"
        >
          <div className="h-6 w-32 animate-pulse rounded bg-muted" />
          <div className="h-5 w-40 animate-pulse rounded bg-muted" />
          <div className="h-5 w-40 animate-pulse rounded bg-muted" />
          <div className="h-6 w-6 animate-pulse rounded bg-muted" />
        </div>
      ))}
      <p className="sr-only">Cargando la guía de programación…</p>
    </div>
  );
}

function EpgError({ onRetry }: { onRetry: () => void }) {
  return (
    <div
      className="flex flex-col items-center justify-center rounded-2xl border border-destructive/40 bg-card px-6 py-16 text-center shadow-subtle"
      data-ocid="epg.error_state"
    >
      <span className="flex h-16 w-16 items-center justify-center rounded-full bg-destructive/15 text-destructive">
        <AlertTriangle className="h-8 w-8" aria-hidden="true" />
      </span>
      <h2 className="mt-5 font-display text-2xl font-bold tracking-tight">
        No se pudo cargar la guía
      </h2>
      <p className="mt-2 max-w-md text-balance text-muted-foreground">
        Revisá la conexión e intentá de nuevo.
      </p>
      <button
        type="button"
        onClick={onRetry}
        className="focus-tv mt-6 inline-flex h-14 items-center rounded-lg bg-primary px-6 text-base font-semibold text-primary-foreground transition-smooth hover:brightness-110"
        data-ocid="epg.retry_button"
      >
        Reintentar
      </button>
    </div>
  );
}

function EpgEmptyChannels() {
  return (
    <div
      className="flex flex-col items-center justify-center rounded-2xl border border-border bg-card px-6 py-16 text-center shadow-subtle"
      data-ocid="epg.empty_state"
    >
      <span className="flex h-16 w-16 items-center justify-center rounded-full bg-muted text-muted-foreground">
        <Tv className="h-8 w-8" aria-hidden="true" />
      </span>
      <h2 className="mt-5 font-display text-2xl font-bold tracking-tight">
        Aún no hay canales
      </h2>
      <p className="mt-2 max-w-md text-balance text-muted-foreground">
        Abrí el panel de administración para cargar una lista M3U.
      </p>
      <Link
        to="/admin"
        className="focus-tv mt-6 inline-flex h-14 items-center rounded-lg bg-primary px-6 text-base font-semibold text-primary-foreground transition-smooth hover:brightness-110"
        data-ocid="epg.open_admin_button"
      >
        Abrir administración
      </Link>
    </div>
  );
}

export default function EpgPage() {
  const statusQuery = useEpgStatus();
  const channelsQuery = useChannels();

  const status = statusQuery.data;
  const channels = channelsQuery.data ?? [];
  const hasGuide = status?.__kind__ === "guideAvailable";

  const isLoading =
    statusQuery.isLoading || (hasGuide && channelsQuery.isLoading);
  const isError = statusQuery.isError || (hasGuide && channelsQuery.isError);

  const subtitle =
    hasGuide && status.__kind__ === "guideAvailable"
      ? `Actualizada ${formatDateTime(status.guideAvailable.lastUpdated)} · ${channels.length} canales`
      : undefined;

  const retry = () => {
    void statusQuery.refetch();
    void channelsQuery.refetch();
  };

  return (
    <Layout>
      <div className="animate-fade-in">
        <EpgHeader subtitle={subtitle} />

        {isLoading ? (
          <EpgLoading />
        ) : isError ? (
          <EpgError onRetry={retry} />
        ) : !hasGuide ? (
          <EpgNoGuideNotice />
        ) : channels.length === 0 ? (
          <EpgEmptyChannels />
        ) : (
          <ul
            className="flex flex-col gap-4"
            aria-label="Programación por canal"
            data-ocid="epg.list"
          >
            {channels.map((channel, index) => (
              <li key={channel.id.toString()}>
                <EpgChannelRow channel={channel} index={index} />
              </li>
            ))}
          </ul>
        )}
      </div>
    </Layout>
  );
}
