import type { ListResult } from "@/backend";
import { AdminField } from "@/components/admin/AdminField";
import { Button } from "@/components/ui/button";
import { isPinError, toSpanishError } from "@/lib/errors";
import { CheckCircle2, Server, XCircle } from "lucide-react";
import { useState } from "react";

interface XtreamFormProps {
  pin: string;
  onAdd: (input: {
    pin: string;
    name: string;
    serverUrl: string;
    username: string;
    password: string;
  }) => Promise<ListResult>;
  isAdding: boolean;
  onPinRejected: () => void;
}

interface XtreamOutcome {
  ok: boolean;
  message: string;
  channelCount?: number;
}

/** Agrega un servidor Xtream Codes. Las credenciales solo se envían, nunca se muestran. */
export function XtreamForm({
  pin,
  onAdd,
  isAdding,
  onPinRejected,
}: XtreamFormProps) {
  const [name, setName] = useState("");
  const [serverUrl, setServerUrl] = useState("");
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [outcome, setOutcome] = useState<XtreamOutcome | null>(null);
  const [isSubmitting, setIsSubmitting] = useState(false);

  const isBusy = isSubmitting || isAdding;

  async function handleAdd() {
    if (isBusy) return;
    if (
      serverUrl.trim().length === 0 ||
      username.trim().length === 0 ||
      password.length === 0
    ) {
      setOutcome({
        ok: false,
        message: "Completá la URL del servidor, el usuario y la contraseña.",
      });
      return;
    }
    setOutcome(null);
    setIsSubmitting(true);

    try {
      const result = await onAdd({
        pin,
        name: name.trim() || "Servidor Xtream",
        serverUrl: serverUrl.trim(),
        username: username.trim(),
        password,
      });
      if (result.__kind__ === "ok") {
        setOutcome({
          ok: true,
          message: "Servidor agregado correctamente.",
          channelCount: Number(result.ok.channelCount),
        });
        setName("");
        setServerUrl("");
        setUsername("");
        setPassword("");
      } else {
        if (isPinError(result.err)) onPinRejected();
        setOutcome({ ok: false, message: toSpanishError(result.err) });
      }
    } catch (error) {
      if (isPinError(error)) onPinRejected();
      setOutcome({ ok: false, message: toSpanishError(error) });
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <section
      className="animate-fade-in rounded-xl border border-border bg-card p-8 shadow-subtle md:p-10"
      aria-labelledby="admin-xtream-title"
      data-ocid="admin.xtream_section"
    >
      <div className="mb-6 flex items-center gap-3">
        <span className="flex h-12 w-12 items-center justify-center rounded-lg bg-primary/15 text-primary">
          <Server className="h-6 w-6" aria-hidden="true" />
        </span>
        <div>
          <h2
            id="admin-xtream-title"
            className="font-display text-2xl font-bold tracking-tight md:text-3xl"
          >
            Servidor Xtream
          </h2>
          <p className="text-sm text-muted-foreground">
            Conectá un servidor Xtream Codes. Sus canales se agregan como una
            lista más.
          </p>
        </div>
      </div>

      <div className="flex flex-col gap-6">
        <AdminField
          id="admin.xtream_name_input"
          label="Nombre de la lista"
          placeholder="Mi servidor Xtream"
          value={name}
          onChange={(event) => setName(event.target.value)}
          hint="Opcional. Si lo dejás vacío se usa «Servidor Xtream»."
        />
        <AdminField
          id="admin.xtream_url_input"
          label="URL del servidor"
          type="url"
          inputMode="url"
          placeholder="http://servidor.com:8080"
          value={serverUrl}
          onChange={(event) => setServerUrl(event.target.value)}
          required
        />
        <div className="grid gap-6 md:grid-cols-2">
          <AdminField
            id="admin.xtream_user_input"
            label="Usuario"
            autoComplete="off"
            value={username}
            onChange={(event) => setUsername(event.target.value)}
            required
          />
          <AdminField
            id="admin.xtream_password_input"
            label="Contraseña"
            type="password"
            autoComplete="new-password"
            value={password}
            onChange={(event) => setPassword(event.target.value)}
            required
          />
        </div>

        <Button
          type="button"
          onClick={handleAdd}
          disabled={isBusy}
          className="focus-tv h-14 rounded-lg bg-primary text-lg font-semibold text-primary-foreground transition-smooth hover:bg-primary/90"
          data-ocid="admin.xtream_add_button"
        >
          {isBusy ? "Agregando servidor…" : "Agregar servidor"}
        </Button>
      </div>

      {outcome && (
        <output
          className={
            outcome.ok
              ? "mt-6 block rounded-lg border border-success/40 bg-success/10 p-5"
              : "mt-6 block rounded-lg border border-destructive/40 bg-destructive/10 p-5"
          }
          aria-live="polite"
          data-ocid={outcome.ok ? "admin.xtream_success" : "admin.xtream_error"}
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
              {outcome.ok && outcome.channelCount !== undefined && (
                <p className="mt-2 font-mono text-base text-muted-foreground">
                  Canales cargados:{" "}
                  <strong className="text-xl text-foreground">
                    {outcome.channelCount}
                  </strong>
                </p>
              )}
            </div>
          </div>
        </output>
      )}
    </section>
  );
}
