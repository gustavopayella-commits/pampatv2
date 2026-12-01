import { Layout } from "@/components/Layout";
import { GuideRefreshSection } from "@/components/admin/GuideRefreshSection";
import { ListManagerSection } from "@/components/admin/ListManagerSection";
import { M3uUploadSection } from "@/components/admin/M3uUploadSection";
import { PinChangeSection } from "@/components/admin/PinChangeSection";
import { PinGate } from "@/components/admin/PinGate";
import { PlaylistForm } from "@/components/admin/PlaylistForm";
import { XtreamForm } from "@/components/admin/XtreamForm";
import { useBackendActor } from "@/hooks/useBackendActor";
import {
  useAddM3uList,
  useAddXtreamList,
  useCatalogSummary,
  useChangePin,
  useDeleteList,
  usePlaylists,
  useRefreshGuide,
  useRefreshXtreamList,
  useSavePlaylist,
} from "@/hooks/useQueries";
import { formatDateTime } from "@/lib/time";
import { LogOut } from "lucide-react";
import { useState } from "react";

const INVALID_PIN_MESSAGE = "PIN incorrecto";
const VERIFY_FAILED_MESSAGE =
  "No se pudo verificar el PIN. Revisá la conexión e intentá de nuevo.";

export default function AdminPage() {
  const [pin, setPin] = useState<string | null>(null);
  const [isVerifying, setIsVerifying] = useState(false);
  const { actor } = useBackendActor();
  const summary = useCatalogSummary();
  const playlists = usePlaylists();
  const savePlaylist = useSavePlaylist();
  const addM3uList = useAddM3uList();
  const addXtreamList = useAddXtreamList();
  const refreshXtreamList = useRefreshXtreamList();
  const deleteList = useDeleteList();
  const changePin = useChangePin();
  const refreshGuide = useRefreshGuide();

  const hasGuide = summary.data?.hasGuide ?? false;

  /**
   * Verifica el PIN usando savePlaylist con una URL deliberadamente inválida.
   * El backend valida primero el PIN y después la URL: #invalidPin significa
   * PIN incorrecto; #invalidUrl significa PIN correcto. Como la URL no es
   * válida, esta comprobación nunca guarda ni modifica el catálogo.
   *
   * Se usa este método existente para que funcione incluso si la interfaz
   * Candid desplegada todavía no incluye verifyAdminPin.
   */
  async function verifyPin(candidate: string): Promise<string | null> {
    if (!actor) return VERIFY_FAILED_MESSAGE;
    setIsVerifying(true);
    try {
      const result = await actor.savePlaylist(candidate, {
        playlistName: "",
        playlistUrl: "pin-check-invalid-url",
      });

      if (result.__kind__ === "err") {
        if (result.err.__kind__ === "invalidPin") {
          return INVALID_PIN_MESSAGE;
        }
        if (result.err.__kind__ === "invalidUrl") {
          setPin(candidate);
          return null;
        }
      }
      return VERIFY_FAILED_MESSAGE;
    } catch {
      return VERIFY_FAILED_MESSAGE;
    } finally {
      setIsVerifying(false);
    }
  }

  function handlePinRejected() {
    setPin(null);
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
          {pin !== null && (
            <button
              type="button"
              onClick={() => setPin(null)}
              className="focus-tv inline-flex h-12 items-center gap-2 rounded-lg px-4 text-sm font-semibold text-muted-foreground transition-smooth hover:bg-secondary hover:text-foreground"
              data-ocid="admin.lock_button"
            >
              <LogOut className="h-4 w-4" aria-hidden="true" />
              Bloquear
            </button>
          )}
        </header>

        {pin === null ? (
          <PinGate onVerify={verifyPin} isVerifying={isVerifying} />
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
              onRefresh={(input) => refreshXtreamList.mutateAsync(input)}
              isDeleting={deleteList.isPending}
              isRefreshing={refreshXtreamList.isPending}
              onPinRejected={handlePinRejected}
            />

            <PlaylistForm
              onSave={(config) => savePlaylist.mutateAsync({ pin, config })}
              isSaving={savePlaylist.isPending}
              onPinRejected={handlePinRejected}
            />

            <div className="grid gap-8 lg:grid-cols-2">
              <PinChangeSection
                onChangePin={(currentPin, newPin) =>
                  changePin.mutateAsync({ pin: currentPin, newPin })
                }
                isChanging={changePin.isPending}
                onPinRejected={handlePinRejected}
              />
              <GuideRefreshSection
                pin={pin}
                hasGuide={hasGuide}
                onRefresh={(guidePin) => refreshGuide.mutateAsync(guidePin)}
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
