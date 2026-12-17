import { Layout } from "@/components/Layout";
import { M3uUploadSection } from "@/components/admin/M3uUploadSection";
import { PlaylistForm } from "@/components/admin/PlaylistForm";
import { ListManagerSection } from "@/components/admin/ListManagerSection";
import { XtreamForm } from "@/components/admin/XtreamForm";
import {
  useAddM3uList,
  useAddXtreamList,
  useCatalogSummary,
  useDeleteList,
  usePlaylists,
  useRefreshXtreamList,
  useSavePlaylist,
} from "@/hooks/useQueries";
import { useState } from "react";

type AdminTab = "file" | "url" | "xtream";

export default function AdminPage() {
  const pin = "local";
  const summary = useCatalogSummary();
  const playlists = usePlaylists();
  const addM3uList = useAddM3uList();
  const savePlaylist = useSavePlaylist();
  const addXtreamList = useAddXtreamList();
  const deleteList = useDeleteList();
  const refreshXtreamList = useRefreshXtreamList();
  const [tab, setTab] = useState<AdminTab>("file");

  const tabClass = (selected: boolean) =>
    `focus-tv rounded-lg px-5 py-3 font-semibold transition-colors ${
      selected
        ? "bg-primary text-primary-foreground"
        : "border border-border bg-card text-foreground hover:bg-muted"
    }`;

  return (
    <Layout>
      <div className="mx-auto flex w-full max-w-5xl flex-col gap-8">
        <header>
          <p className="text-sm font-semibold uppercase tracking-widest text-muted-foreground">
            PampaTV · Este dispositivo
          </p>
          <h1 className="font-display text-3xl font-bold tracking-tight md:text-4xl">
            Mis listas
          </h1>
          <p className="mt-2 text-muted-foreground">
            Tus listas y favoritos se guardan localmente en este dispositivo.
            No se comparten con otros usuarios.
          </p>
        </header>

        <div className="flex flex-wrap gap-6 rounded-lg border border-border bg-card px-6 py-4 font-mono text-sm text-muted-foreground">
          <span>
            Canales: <strong className="text-foreground">{Number(summary.data?.channelCount ?? 0n)}</strong>
          </span>
          <span>
            Categorías: <strong className="text-foreground">{Number(summary.data?.categoryCount ?? 0n)}</strong>
          </span>
          <span>
            Listas: <strong className="text-foreground">{Number(summary.data?.listCount ?? 0n)}</strong>
          </span>
          <span>
            EPG: <strong className="text-foreground">{summary.data?.hasGuide ? "sí" : "no"}</strong>
          </span>
        </div>

        <div className="flex flex-wrap gap-3" role="group" aria-label="Método para cargar una lista">
          <button type="button" className={tabClass(tab === "file")} aria-pressed={tab === "file"} onClick={() => setTab("file")}>
            Cargar archivo M3U
          </button>
          <button type="button" className={tabClass(tab === "url")} aria-pressed={tab === "url"} onClick={() => setTab("url")}>
            Cargar mediante link
          </button>
          <button type="button" className={tabClass(tab === "xtream")} aria-pressed={tab === "xtream"} onClick={() => setTab("xtream")}>
            Xtream Codes
          </button>
        </div>

        {tab === "file" && (
          <M3uUploadSection
            pin={pin}
            onUpload={(input) => addM3uList.mutateAsync(input)}
            isUploading={addM3uList.isPending}
            onPinRejected={() => {}}
          />
        )}

        {tab === "url" && (
          <PlaylistForm
            onSave={(config) => savePlaylist.mutateAsync({ pin, config })}
            isSaving={savePlaylist.isPending}
            onPinRejected={() => {}}
          />
        )}

        {tab === "xtream" && (
          <XtreamForm
            pin={pin}
            onAdd={(input) => addXtreamList.mutateAsync(input)}
            isAdding={addXtreamList.isPending}
            onPinRejected={() => {}}
          />
        )}

        <ListManagerSection
          pin={pin}
          lists={playlists.data ?? []}
          isLoading={playlists.isLoading}
          onDelete={(input) => deleteList.mutateAsync(input)}
          onRefresh={(input) => refreshXtreamList.mutateAsync(input)}
          isDeleting={deleteList.isPending}
          isRefreshing={refreshXtreamList.isPending}
          onPinRejected={() => {}}
        />

        <p className="rounded-lg border border-border bg-muted/30 p-4 text-sm text-muted-foreground">
          Podés cargar listas desde un archivo M3U/M3U8 o pegar un enlace directo
          a una lista M3U/M3U8. La carga mediante enlace requiere que el servidor
          de la lista permita conexiones desde la aplicación (CORS). Si el
          proveedor bloquea esas conexiones, descargá la lista y usá la opción
          de archivo.
        </p>
      </div>
    </Layout>
  );
}