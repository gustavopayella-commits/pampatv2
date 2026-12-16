import { Layout } from "@/components/Layout";
import { GuideRefreshSection } from "@/components/admin/GuideRefreshSection";
import { ListManagerSection } from "@/components/admin/ListManagerSection";
import { M3uUploadSection } from "@/components/admin/M3uUploadSection";
import { PlaylistForm } from "@/components/admin/PlaylistForm";
import { XtreamForm } from "@/components/admin/XtreamForm";
import {
  useAddM3uList,
  useAddXtreamList,
  useCatalogSummary,
  useDeleteList,
  usePlaylists,
  useRefreshGuide,
  useRefreshXtreamList,
  useSavePlaylist,
} from "@/hooks/useQueries";
import { formatDateTime } from "@/lib/time";
import { useBackendActor } from "@/hooks/useBackendActor";
import { Button } from "@/components/ui/button";

export default function AdminPage() {
  // PIN deshabilitado: se conserva una cadena vacía por compatibilidad.
  const pin = "";

  const backend = useBackendActor();
  const summary = useCatalogSummary();
  const playlists = usePlaylists();

  const savePlaylist = useSavePlaylist();
  const addM3uList = useAddM3uList();
  const addXtreamList = useAddXtreamList();
  const refreshXtreamList = useRefreshXtreamList();
  const deleteList = useDeleteList();
  const refreshGuide = useRefreshGuide();

  const hasGuide = summary.data?.hasGuide ?? false;

  function handlePinRejected() {
    // El acceso sin PIN está habilitado.
  }

  return (
    <Layout>
      <div className="mx-auto w-full max-w-4xl">
        <header className="mb-8 flex flex-wrap items-end justify-between gap-4">
          <div>
            <p className="text-sm font-semibold uppercase tracking-widest text-muted-foreground">
              Panel de administración
            </p>

            <h1 className="font-display text-3xl font-bold tracking-tight md:text-4xl">
              Administración
            </h1>
          </div>
        </header>

        {!backend.actor ? (
          <section className="rounded-xl border border-border bg-card p-6">
            <h2 className="text-xl font-semibold">
              Conectando con el backend
            </h2>

            <p className="mt-2 text-muted-foreground">
              {backend.isFetching
                ? "Esperá unos segundos mientras se establece la conexión."
                : "No se pudo inicializar el backend. Verificá que esté publicado junto con el frontend."}
            </p>

            {backend.error && (
              <p className="mt-3 break-words text-sm text-destructive">
                Detalle:{" "}
                {backend.error instanceof Error
                  ? backend.error.message
                  : String(backend.error)}
              </p>
            )}

            {!backend.isFetching && (
              <Button
                type="button"
                className="mt-4"
                onClick={() => void backend.retry()}
              >
                Reintentar conexión
              </Button>
            )}
          </section>
        ) : (
          <div className="flex flex-col gap-8">
            {summary.data && (
              <div
                className="flex flex-wrap items-center gap-x-8 gap-y-2 rounded-lg border border-border bg-card/60 px-6 py-4 font-mono text-sm text-muted-foreground"
                data-ocid="admin.summary_panel"
              >
                <span>
                  Canales:{" "}
                  <strong className="text-foreground">
                    {Number(summary.data.channelCount)}
                  </strong>
                </span>

                <span>
                  Categorías:{" "}
                  <strong className="text-foreground">
                    {Number(summary.data.categoryCount)}
                  </strong>
                </span>

                <span>
                  Guía:{" "}
                  <strong className="text-foreground">
                    {summary.data.hasGuide ? "sí" : "no"}
                  </strong>
                </span>

                {summary.data.lastUpdated !== undefined && (
                  <span>
                    Actualizado:{" "}
                    <strong className="text-foreground">
                      {formatDateTime(summary.data.lastUpdated)}
                    </strong>
                  </span>
                )}
              </div>
            )}

            <M3uUploadSection
              pin={pin}
              onUpload={(input) => addM3uList.mutateAsync(input)}
              isUploading={addM3uList.isPending}
              onPinRejected={handlePinRejected}
            />

            <XtreamForm
              pin={pin}
              onAdd={(input) => addXtreamList.mutateAsync(input)}
              isAdding={addXtreamList.isPending}
              onPinRejected={handlePinRejected}
            />

            <ListManagerSection
              pin={pin}
              lists={playlists.data ?? []}
              isLoading={playlists.isLoading}
              onDelete={(input) => deleteList.mutateAsync(input)}
              onRefresh={(input) =>
                refreshXtreamList.mutateAsync(input)
              }
              isDeleting={deleteList.isPending}
              isRefreshing={refreshXtreamList.isPending}
              onPinRejected={handlePinRejected}
            />

            <PlaylistForm
              onSave={(config) =>
                savePlaylist.mutateAsync({ pin, config })
              }
              isSaving={savePlaylist.isPending}
              onPinRejected={handlePinRejected}
            />

            <div className="grid gap-8 lg:grid-cols-2">
              <GuideRefreshSection
                pin={pin}
                hasGuide={hasGuide}
                onRefresh={(guidePin) =>
                  refreshGuide.mutateAsync(guidePin)
                }
                isRefreshing={refreshGuide.isPending}
                onPinRejected={handlePinRejected}
              />
            </div>
          </div>
        )}
      </div>
    </Layout>
  );
}
