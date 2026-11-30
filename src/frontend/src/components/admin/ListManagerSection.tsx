import type { ListId, ListInfo, ListResult, PinResult } from "@/backend";
import { ListKind, ListStatus } from "@/backend";
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
  AlertDialogTrigger,
} from "@/components/ui/alert-dialog";
import { Button } from "@/components/ui/button";
import { isPinError, toSpanishError } from "@/lib/errors";
import { formatDateTime } from "@/lib/time";
import { ListVideo, RefreshCw, Trash2 } from "lucide-react";
import { useState } from "react";

interface ListManagerSectionProps {
  pin: string;
  lists: ListInfo[];
  isLoading: boolean;
  onDelete: (input: { pin: string; listId: ListId }) => Promise<PinResult>;
  onRefresh: (input: { pin: string; listId: ListId }) => Promise<ListResult>;
  isDeleting: boolean;
  isRefreshing: boolean;
  onPinRejected: () => void;
}

const KIND_LABELS: Record<ListKind, string> = {
  [ListKind.m3uFile]: "Archivo M3U",
  [ListKind.m3uUrl]: "URL M3U",
  [ListKind.xtream]: "Servidor Xtream",
};

interface Feedback {
  ok: boolean;
  message: string;
}

/** Lista todas las listas cargadas con opciones de borrar y actualizar. */
export function ListManagerSection({
  pin,
  lists,
  isLoading,
  onDelete,
  onRefresh,
  isDeleting,
  isRefreshing,
  onPinRejected,
}: ListManagerSectionProps) {
  const [feedback, setFeedback] = useState<Feedback | null>(null);

  async function handleDelete(listId: ListId) {
    setFeedback(null);
    try {
      const result = await onDelete({ pin, listId });
      if (result.__kind__ === "ok") {
        setFeedback({ ok: true, message: "Lista borrada correctamente." });
      } else {
        if (isPinError(result.err)) onPinRejected();
        setFeedback({ ok: false, message: toSpanishError(result.err) });
      }
    } catch (error) {
      if (isPinError(error)) onPinRejected();
      setFeedback({ ok: false, message: toSpanishError(error) });
    }
  }

  async function handleRefresh(listId: ListId) {
    setFeedback(null);
    try {
      const result = await onRefresh({ pin, listId });
      if (result.__kind__ === "ok") {
        setFeedback({
          ok: true,
          message: `Canales actualizados: ${Number(result.ok.channelCount)}.`,
        });
      } else {
        if (isPinError(result.err)) onPinRejected();
        setFeedback({ ok: false, message: toSpanishError(result.err) });
      }
    } catch (error) {
      if (isPinError(error)) onPinRejected();
      setFeedback({ ok: false, message: toSpanishError(error) });
    }
  }

  return (
    <section
      className="animate-fade-in rounded-xl border border-border bg-card p-8 shadow-subtle md:p-10"
      aria-labelledby="admin-lists-title"
      data-ocid="admin.lists_section"
    >
      <div className="mb-6 flex items-center gap-3">
        <span className="flex h-12 w-12 items-center justify-center rounded-lg bg-primary/15 text-primary">
          <ListVideo className="h-6 w-6" aria-hidden="true" />
        </span>
        <div>
          <h2
            id="admin-lists-title"
            className="font-display text-2xl font-bold tracking-tight md:text-3xl"
          >
            Listas cargadas
          </h2>
          <p className="text-sm text-muted-foreground">
            Administrá las listas de archivo, URL y servidores Xtream.
          </p>
        </div>
      </div>

      {isLoading ? (
        <p
          className="text-base text-muted-foreground"
          data-ocid="admin.lists_loading"
        >
          Cargando listas…
        </p>
      ) : lists.length === 0 ? (
        <p
          className="rounded-lg border border-dashed border-border bg-muted/40 px-6 py-8 text-center text-base text-muted-foreground"
          data-ocid="admin.lists_empty_state"
        >
          Todavía no hay listas cargadas.
        </p>
      ) : (
        <ul className="flex flex-col gap-3">
          {lists.map((list) => (
            <li
              key={list.id.toString()}
              className="flex flex-col gap-4 rounded-lg border border-border bg-muted/30 p-5 md:flex-row md:items-center md:justify-between"
              data-ocid="admin.list_row"
            >
              <div className="min-w-0">
                <div className="flex flex-wrap items-center gap-2">
                  <p className="truncate text-lg font-semibold text-foreground">
                    {list.name}
                  </p>
                  <span className="rounded-full bg-secondary px-3 py-0.5 text-xs font-semibold uppercase tracking-wider text-secondary-foreground">
                    {KIND_LABELS[list.kind]}
                  </span>
                  <span
                    className={
                      list.status === ListStatus.ready
                        ? "rounded-full bg-success/15 px-3 py-0.5 text-xs font-semibold uppercase tracking-wider text-success"
                        : "rounded-full bg-destructive/15 px-3 py-0.5 text-xs font-semibold uppercase tracking-wider text-destructive"
                    }
                  >
                    {list.status === ListStatus.ready ? "Lista" : "Error"}
                  </span>
                </div>
                <p className="mt-1 font-mono text-sm text-muted-foreground">
                  {Number(list.channelCount)} canales ·{" "}
                  {Number(list.categoryCount)} categorías
                  {list.lastUpdated !== undefined
                    ? ` · ${formatDateTime(list.lastUpdated)}`
                    : ""}
                </p>
                {list.status === ListStatus.error && list.lastError && (
                  <p className="mt-1 text-sm font-medium text-destructive">
                    {list.lastError}
                  </p>
                )}
              </div>

              <div className="flex shrink-0 flex-wrap items-center gap-2">
                {list.kind === ListKind.xtream && (
                  <Button
                    type="button"
                    variant="secondary"
                    disabled={isRefreshing}
                    onClick={() => handleRefresh(list.id)}
                    className="focus-tv h-11 rounded-lg px-4 text-sm font-semibold transition-smooth"
                    data-ocid="admin.list_refresh_button"
                  >
                    <RefreshCw
                      className={
                        isRefreshing ? "h-4 w-4 animate-spin" : "h-4 w-4"
                      }
                      aria-hidden="true"
                    />
                    Actualizar canales
                  </Button>
                )}

                <AlertDialog>
                  <AlertDialogTrigger asChild>
                    <Button
                      type="button"
                      variant="destructive"
                      disabled={isDeleting}
                      className="focus-tv h-11 rounded-lg px-4 text-sm font-semibold transition-smooth"
                      data-ocid="admin.list_delete_button"
                    >
                      <Trash2 className="h-4 w-4" aria-hidden="true" />
                      Borrar
                    </Button>
                  </AlertDialogTrigger>
                  <AlertDialogContent data-ocid="admin.list_delete_dialog">
                    <AlertDialogHeader>
                      <AlertDialogTitle>
                        ¿Borrar «{list.name}»?
                      </AlertDialogTitle>
                      <AlertDialogDescription>
                        Se eliminarán la lista y todos sus canales del catálogo.
                        Esta acción no se puede deshacer.
                      </AlertDialogDescription>
                    </AlertDialogHeader>
                    <AlertDialogFooter>
                      <AlertDialogCancel
                        className="focus-tv h-11 rounded-lg"
                        data-ocid="admin.list_delete_cancel"
                      >
                        Cancelar
                      </AlertDialogCancel>
                      <AlertDialogAction
                        className="focus-tv h-11 rounded-lg bg-destructive text-destructive-foreground hover:bg-destructive/90"
                        onClick={() => handleDelete(list.id)}
                        data-ocid="admin.list_delete_confirm"
                      >
                        Borrar lista
                      </AlertDialogAction>
                    </AlertDialogFooter>
                  </AlertDialogContent>
                </AlertDialog>
              </div>
            </li>
          ))}
        </ul>
      )}

      {feedback && (
        <output
          className={
            feedback.ok
              ? "mt-6 block rounded-lg border border-success/40 bg-success/10 p-4 text-base font-medium text-success"
              : "mt-6 block rounded-lg border border-destructive/40 bg-destructive/10 p-4 text-base font-medium text-destructive"
          }
          aria-live="polite"
          data-ocid={
            feedback.ok
              ? "admin.list_delete_success"
              : "admin.list_delete_error"
          }
        >
          {feedback.message}
        </output>
      )}
    </section>
  );
}
