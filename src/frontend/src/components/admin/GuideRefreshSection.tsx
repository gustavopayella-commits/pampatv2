import type { EpgStatus } from "@/backend";
import { Button } from "@/components/ui/button";
import { isPinError, toSpanishError } from "@/lib/errors";
import { RefreshCw, Tv } from "lucide-react";
import { useState } from "react";

interface GuideRefreshSectionProps {
  pin: string;
  hasGuide: boolean;
  onRefresh: (pin: string) => Promise<EpgStatus>;
  isRefreshing: boolean;
  onPinRejected: () => void;
}

/** Acción secundaria: actualizar la guía XMLTV cuando la lista tiene una. */
export function GuideRefreshSection({
  pin,
  hasGuide,
  onRefresh,
  isRefreshing,
  onPinRejected,
}: GuideRefreshSectionProps) {
  const [feedback, setFeedback] = useState<{
    ok: boolean;
    message: string;
  } | null>(null);

  async function handleRefresh() {
    setFeedback(null);
    try {
      const status = await onRefresh(pin);
      if (status.__kind__ === "guideAvailable") {
        setFeedback({
          ok: true,
          message: `Guía actualizada: ${Number(status.guideAvailable.programmeCount)} programas.`,
        });
      } else {
        setFeedback({
          ok: false,
          message:
            "No se pudo actualizar la guía. Verificá que la lista tenga una URL XMLTV y que el PIN siga siendo válido.",
        });
      }
    } catch (error) {
      if (isPinError(error)) onPinRejected();
      setFeedback({ ok: false, message: toSpanishError(error) });
    }
  }

  return (
    <section
      className="rounded-xl border border-border bg-card p-8 shadow-subtle"
      aria-labelledby="admin-guide-title"
      data-ocid="admin.guide_section"
    >
      <div className="mb-4 flex items-center gap-3">
        <span className="flex h-10 w-10 items-center justify-center rounded-lg bg-muted text-muted-foreground">
          <Tv className="h-5 w-5" aria-hidden="true" />
        </span>
        <h2
          id="admin-guide-title"
          className="font-display text-xl font-bold tracking-tight"
        >
          Guía de programación
        </h2>
      </div>

      <p className="mb-5 text-base text-muted-foreground">
        {hasGuide
          ? "La lista tiene una guía XMLTV. Podés volver a descargarla para refrescar la programación."
          : "Esta lista no incluye guía de programación. Agregá una URL XMLTV arriba y guardá la lista."}
      </p>

      <Button
        type="button"
        variant="secondary"
        disabled={!hasGuide || isRefreshing}
        onClick={handleRefresh}
        className="focus-tv h-12 rounded-lg px-6 text-base font-semibold transition-smooth"
        data-ocid="admin.refresh_guide_button"
      >
        <RefreshCw
          className={isRefreshing ? "h-5 w-5 animate-spin" : "h-5 w-5"}
          aria-hidden="true"
        />
        {isRefreshing ? "Actualizando guía…" : "Actualizar guía"}
      </Button>

      {feedback && (
        <output
          className={
            feedback.ok
              ? "mt-4 block text-base font-medium text-success"
              : "mt-4 block text-base font-medium text-warning"
          }
          aria-live="polite"
          data-ocid={
            feedback.ok
              ? "admin.guide_success_state"
              : "admin.guide_error_state"
          }
        >
          {feedback.message}
        </output>
      )}
    </section>
  );
}
