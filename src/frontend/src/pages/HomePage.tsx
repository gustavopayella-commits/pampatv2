

import type { Channel } from "@/backend";
import { Layout } from "@/components/Layout";
import {
  ALL_CATEGORY,
  type CategoryEntry,
  CategorySidebar,
  FAVORITES_CATEGORY,
} from "@/components/channel/CategorySidebar";
import { ChannelCard } from "@/components/channel/ChannelCard";
import {
  useCatalogSummary,
  useCategories,
  useChannels,
} from "@/hooks/useQueries";
import { useFavoriteIds } from "@/store/favorites";
import { Link } from "@tanstack/react-router";
import { AlertTriangle, RefreshCw, Tv } from "lucide-react";
import { useMemo, useState } from "react";

const GRID_CLASS =
  "grid grid-cols-1 gap-5 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4 md:gap-6";

export default function HomePage() {
  const [activeKey, setActiveKey] = useState<string>("all");

  const summary = useCatalogSummary();
  const categories = useCategories();
  const channels = useChannels();
  const favoriteIds = useFavoriteIds();

  const allChannels = channels.data ?? [];
  const favoriteSet = useMemo(() => new Set(favoriteIds), [favoriteIds]);

  const entries = useMemo<CategoryEntry[]>(() => {
    const groups = (categories.data ?? []).map((category) => ({
      key: category.id.toString(),
      label: category.name,
      count: Number(category.channelCount),
    }));

    return [
      { ...ALL_CATEGORY, count: allChannels.length },
      { ...FAVORITES_CATEGORY, count: favoriteSet.size },
      ...groups,
    ];
  }, [categories.data, allChannels.length, favoriteSet]);

  const visibleChannels = useMemo(() => {
    if (activeKey === "all") return allChannels;

    if (activeKey === "favorites") {
      return allChannels.filter((channel) =>
        favoriteSet.has(channel.id.toString()),
      );
    }

    return allChannels.filter(
      (channel) => channel.categoryId.toString() === activeKey,
    );
  }, [activeKey, allChannels, favoriteSet]);

  const activeLabel =
    entries.find((entry) => entry.key === activeKey)?.label ?? "Todos";

  const isLoading =
    summary.isLoading || categories.isLoading || channels.isLoading;

  const isError =
    summary.isError || categories.isError || channels.isError;

  const channelCount = summary.data?.channelCount ?? 0n;

  // Solo se considera vacío cuando el resumen confirma cero canales.
  const isEmptyCatalog =
    !isLoading &&
    !isError &&
    summary.data !== undefined &&
    channelCount === 0n;

  // El resumen tiene canales, pero la consulta no los devuelve.
  const isCatalogMismatch =
    !isLoading &&
    !isError &&
    channelCount > 0n &&
    allChannels.length === 0;

  const sidebar = (
    <CategorySidebar
      entries={entries}
      activeKey={activeKey}
      onSelect={setActiveKey}
    />
  );

  return (
    <Layout sidebar={sidebar}>
      <div className="animate-fade-in">
        <header className="mb-8 flex flex-wrap items-end justify-between gap-4">
          <div>
            <p className="text-sm font-semibold uppercase tracking-widest text-muted-foreground">
              {summary.data?.playlistName || "Catálogo compartido"}
            </p>

            <h1 className="mt-1 font-display text-3xl font-bold tracking-tight md:text-4xl">
              {activeLabel}
            </h1>
          </div>

          {!isLoading && !isError && !isEmptyCatalog && (
            <p className="font-mono text-sm text-muted-foreground">
              {visibleChannels.length}{" "}
              {visibleChannels.length === 1 ? "canal" : "canales"}
            </p>
          )}
        </header>

        {isLoading && <LoadingState />}

        {isError && (
          <ErrorState
            onRetry={() => {
              void Promise.all([
                summary.refetch(),
                categories.refetch(),
                channels.refetch(),
              ]);
            }}
          />
        )}

        {isEmptyCatalog && <EmptyCatalogState />}

        {isCatalogMismatch && (
          <CatalogSyncState
            onRetry={() => {
              void Promise.all([
                summary.refetch(),
                categories.refetch(),
                channels.refetch(),
              ]);
            }}
          />
        )}

        {!isLoading &&
          !isError &&
          !isEmptyCatalog &&
          !isCatalogMismatch && (
            <ChannelGrid
              channels={visibleChannels}
              isFavoritesView={activeKey === "favorites"}
            />
          )}
      </div>
    </Layout>
  );
}

function ChannelGrid({
  channels,
  isFavoritesView,
}: {
  channels: Channel[];
  isFavoritesView: boolean;
}) {
  if (channels.length === 0) {
    return isFavoritesView ? <EmptyFavoritesState /> : <EmptyCategoryState />;
  }

  return (
    <div className={GRID_CLASS} data-ocid="channel.grid">
      {channels.map((channel, index) => (
        <ChannelCard
          key={channel.id.toString()}
          channel={channel}
          index={index + 1}
        />
      ))}
    </div>
  );
}

function LoadingState() {
  const ids = Array.from({ length: 8 }, (_, i) => `skeleton-${i}`);

  return (
    <div
      className={GRID_CLASS}
      aria-busy="true"
      aria-live="polite"
      data-ocid="channel.loading_state"
    >
      <span className="sr-only">Cargando canales…</span>

      {ids.map((id) => (
        <div
          key={id}
          className="overflow-hidden rounded-xl border border-border bg-card shadow-subtle"
        >
          <div className="aspect-video animate-pulse bg-muted" />

          <div className="space-y-2 p-4">
            <div className="h-5 w-3/4 animate-pulse rounded bg-muted" />
            <div className="h-4 w-1/2 animate-pulse rounded bg-muted" />
          </div>
        </div>
      ))}
    </div>
  );
}

function ErrorState({ onRetry }: { onRetry: () => void }) {
  return (
    <div
      className="flex flex-col items-center justify-center rounded-xl border border-border bg-card px-6 py-16 text-center shadow-subtle"
      data-ocid="channel.error_state"
    >
      <AlertTriangle className="h-12 w-12 text-warning" aria-hidden="true" />

      <h2 className="mt-4 font-display text-2xl font-bold tracking-tight">
        No se pudo cargar el catálogo
      </h2>

      <p className="mt-2 max-w-md text-muted-foreground">
        Revisá la conexión e intentá de nuevo. Si el problema continúa, el
        administrador puede volver a cargar la lista.
      </p>

      <button
        type="button"
        onClick={onRetry}
        className="focus-tv mt-6 inline-flex h-14 items-center gap-2 rounded-lg bg-primary px-6 text-base font-semibold text-primary-foreground transition-smooth hover:bg-primary/90"
        data-ocid="channel.retry_button"
      >
        <RefreshCw className="h-5 w-5" aria-hidden="true" />
        Reintentar
      </button>
    </div>
  );
}

function CatalogSyncState({ onRetry }: { onRetry: () => void }) {
  return (
    <div className="flex flex-col items-center justify-center rounded-xl border border-border bg-card px-6 py-16 text-center shadow-subtle">
      <RefreshCw className="h-12 w-12 text-primary" aria-hidden="true" />

      <h2 className="mt-4 font-display text-2xl font-bold tracking-tight">
        Catálogo detectado
      </h2>

      <p className="mt-2 max-w-md text-muted-foreground">
        La administración informa que hay canales cargados, pero todavía no
        se pudieron recuperar para mostrarlos. Intentá actualizar el catálogo.
      </p>

      <button
        type="button"
        onClick={onRetry}
        className="focus-tv mt-6 inline-flex h-14 items-center gap-2 rounded-lg bg-primary px-6 text-base font-semibold text-primary-foreground transition-smooth hover:bg-primary/90"
      >
        <RefreshCw className="h-5 w-5" aria-hidden="true" />
        Actualizar canales
      </button>
    </div>
  );
}

function EmptyCatalogState() {
  return (
    <div
      className="flex flex-col items-center justify-center rounded-xl border border-border bg-card px-6 py-20 text-center shadow-subtle"
      data-ocid="channel.empty_state"
    >
      <div className="flex h-20 w-20 items-center justify-center rounded-full bg-muted">
        <Tv className="h-10 w-10 text-muted-foreground" aria-hidden="true" />
      </div>

      <h2 className="mt-6 font-display text-3xl font-bold tracking-tight">
        Aún no hay canales
      </h2>

      <p className="mt-3 max-w-md text-lg text-muted-foreground">
        Abrí el panel de administración para cargar una lista M3U y empezar a
        ver los canales en pampaTv.
      </p>

      <Link
        to="/admin"
        className="focus-tv mt-8 inline-flex h-14 items-center gap-2 rounded-lg bg-primary px-7 text-base font-semibold text-primary-foreground transition-smooth hover:bg-primary/90"
        data-ocid="channel.open_admin_button"
      >
        Abrir administración
      </Link>
    </div>
  );
}

function EmptyFavoritesState() {
  return (
    <div
      className="flex flex-col items-center justify-center rounded-xl border border-border bg-card px-6 py-20 text-center shadow-subtle"
      data-ocid="channel.favorites_empty_state"
    >
      <div className="flex h-20 w-20 items-center justify-center rounded-full bg-muted">
        <Tv className="h-10 w-10 text-muted-foreground" aria-hidden="true" />
      </div>

      <h2 className="mt-6 font-display text-2xl font-bold tracking-tight">
        Todavía no tenés favoritos
      </h2>

      <p className="mt-2 max-w-md text-muted-foreground">
        Marcá canales con la estrella para encontrarlos rápido en esta sección.
      </p>
    </div>
  );
}

function EmptyCategoryState() {
  return (
    <div
      className="flex flex-col items-center justify-center rounded-xl border border-border bg-card px-6 py-20 text-center shadow-subtle"
      data-ocid="channel.category_empty_state"
    >
      <Tv className="h-10 w-10 text-muted-foreground" aria-hidden="true" />

      <h2 className="mt-4 font-display text-2xl font-bold tracking-tight">
        Esta categoría no tiene canales
      </h2>

      <p className="mt-2 max-w-md text-muted-foreground">
        Elegí otra categoría en el menú lateral para ver más canales.
      </p>
    </div>
  );
}
