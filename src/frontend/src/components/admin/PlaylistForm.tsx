import type { AdminResult, PlaylistConfig } from "@/backend";
import { AdminField } from "@/components/admin/AdminField";
import { Button } from "@/components/ui/button";
import { isPinError, toSpanishError } from "@/lib/errors";
import { CheckCircle2, ListVideo, XCircle } from "lucide-react";
import { type FormEvent, useState } from "react";

interface PlaylistFormProps {
  onSave: (config: PlaylistConfig) => Promise<AdminResult>;
  isSaving: boolean;
  onPinRejected: () => void;
}

interface SaveOutcome {
  ok: boolean;
  message: string;
  channelCount?: number;
  categoryCount?: number;
  hasGuide?: boolean;
}

/** Paso 2: formulario de la lista M3U. Solo se muestra tras validar el PIN. */
export function PlaylistForm({
  onSave,
  isSaving,
  onPinRejected,
}: PlaylistFormProps) {
  const [playlistUrl, setPlaylistUrl] = useState("");
  const [guideUrl, setGuideUrl] = useState("");
  const [userAgent, setUserAgent] = useState("");
  const [referrer, setReferrer] = useState("");
  const [outcome, setOutcome] = useState<SaveOutcome | null>(null);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (playlistUrl.trim().length === 0) {
      setOutcome({ ok: false, message: "Ingresá la URL de la lista M3U." });
      return;
    }
    setOutcome(null);

    const config: PlaylistConfig = {
      playlistUrl: playlistUrl.trim(),
      playlistName: "Lista pampaTv",
      guideUrl: guideUrl.trim() ? guideUrl.trim() : undefined,
      defaultUserAgent: userAgent.trim() ? userAgent.trim() : undefined,
      defaultReferrer: referrer.trim() ? referrer.trim() : undefined,
    };

    try {
      const result = await onSave(config);
      if (result.__kind__ === "ok") {
        setOutcome({
          ok: true,
          message: "Lista guardada correctamente.",
          channelCount: Number(result.ok.channelCount),
          categoryCount: Number(result.ok.categoryCount),
          hasGuide: result.ok.hasGuide,
        });
      } else {
        if (isPinError(result.err)) onPinRejected();
        setOutcome({ ok: false, message: toSpanishError(result.err) });
      }
    } catch (error) {
      if (isPinError(error)) onPinRejected();
      setOutcome({ ok: false, message: toSpanishError(error) });
    }
  }

  return (
    <section
      className="animate-fade-in rounded-xl border border-border bg-card p-8 shadow-subtle md:p-10"
      aria-labelledby="admin-playlist-title"
      data-ocid="admin.playlist_section"
    >
      <div className="mb-6 flex items-center gap-3">
        <span className="flex h-12 w-12 items-center justify-center rounded-lg bg-primary/15 text-primary">
          <ListVideo className="h-6 w-6" aria-hidden="true" />
        </span>
        <div>
          <h2
            id="admin-playlist-title"
            className="font-display text-2xl font-bold tracking-tight md:text-3xl"
          >
            Lista M3U compartida
          </h2>
          <p className="text-sm text-muted-foreground">
            pampaTv descarga y organiza la lista en canales y categorías.
          </p>
        </div>
      </div>

      <form onSubmit={handleSubmit} className="flex flex-col gap-6">
        <AdminField
          id="admin.playlist_url_input"
          label="URL de la lista M3U"
          type="url"
          inputMode="url"
          placeholder="https://ejemplo.com/lista.m3u"
          value={playlistUrl}
          onChange={(event) => setPlaylistUrl(event.target.value)}
          required
        />
        <AdminField
          id="admin.guide_url_input"
          label="URL de guía XMLTV (opcional)"
          type="url"
          inputMode="url"
          placeholder="https://ejemplo.com/guia.xml"
          value={guideUrl}
          onChange={(event) => setGuideUrl(event.target.value)}
          hint="Si la lista incluye guía de programación, pegá el enlace XMLTV."
        />
        <div className="grid gap-6 md:grid-cols-2">
          <AdminField
            id="admin.user_agent_input"
            label="User-Agent por defecto"
            placeholder="VLC/3.0.20 LibVLC/3.0.20"
            value={userAgent}
            onChange={(event) => setUserAgent(event.target.value)}
            hint="Opcional. Se usa cuando el canal no define uno."
          />
          <AdminField
            id="admin.referrer_input"
            label="Referer por defecto"
            placeholder="https://ejemplo.com/"
            value={referrer}
            onChange={(event) => setReferrer(event.target.value)}
            hint="Opcional. Se usa cuando el canal no define uno."
          />
        </div>

        <Button
          type="submit"
          disabled={isSaving}
          className="focus-tv h-14 rounded-lg bg-primary text-lg font-semibold text-primary-foreground transition-smooth hover:bg-primary/90"
          data-ocid="admin.save_playlist_button"
        >
          {isSaving ? "Guardando lista…" : "Guardar lista"}
        </Button>
      </form>

      {outcome && (
        <output
          className={
            outcome.ok
              ? "mt-6 block rounded-lg border border-success/40 bg-success/10 p-5"
              : "mt-6 block rounded-lg border border-destructive/40 bg-destructive/10 p-5"
          }
          aria-live="polite"
          data-ocid={
            outcome.ok ? "admin.save_success_state" : "admin.save_error_state"
          }
        >
          <div className="flex items-start gap-3">
            {outcome.ok ? (
              <CheckCircle2
                className="mt-0.5 h-6 w-6 shrink-0 text-success"
                aria-hidden="true"
              />
            ) : (
              <XCircle
                className="mt-0.5 h-6 w-6 shrink-0 text-destructive"
                aria-hidden="true"
              />
            )}
            <div className="min-w-0">
              <p className="text-lg font-semibold text-foreground">
                {outcome.message}
              </p>
              {outcome.ok && (
                <dl className="mt-3 flex flex-wrap gap-x-8 gap-y-2 font-mono text-base text-muted-foreground">
                  <div className="flex items-baseline gap-2">
                    <dt>Canales cargados:</dt>
                    <dd className="text-xl font-semibold text-foreground">
                      {outcome.channelCount}
                    </dd>
                  </div>
                  <div className="flex items-baseline gap-2">
                    <dt>Categorías:</dt>
                    <dd className="text-xl font-semibold text-foreground">
                      {outcome.categoryCount}
                    </dd>
                  </div>
                  <div className="flex items-baseline gap-2">
                    <dt>Guía:</dt>
                    <dd className="text-xl font-semibold text-foreground">
                      {outcome.hasGuide ? "encontrada" : "no incluida"}
                    </dd>
                  </div>
                </dl>
              )}
            </div>
          </div>
        </output>
      )}
    </section>
  );
}
