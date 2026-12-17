import { AdminField } from "@/components/admin/AdminField";
import { Button } from "@/components/ui/button";
import { Lock } from "lucide-react";
import { type FormEvent, useState } from "react";

interface PinGateProps {
  /** Verifica el PIN contra el backend; devuelve un mensaje de error o null. */
  onVerify: (pin: string) => Promise<string | null>;
  isVerifying: boolean;
}

/** Paso 1: puerta de PIN. No desbloquea el formulario hasta que el backend acepta. */
export function PinGate({ onVerify, isVerifying }: PinGateProps) {
  const [pin, setPin] = useState("");
  const [error, setError] = useState<string | null>(null);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (pin.trim().length === 0) {
      setError("Ingresá el PIN de administración.");
      return;
    }
    setError(null);
    const message = await onVerify(pin.trim());
    if (message) {
      setError(message);
      setPin("");
    }
  }

  return (
    <section
      className="mx-auto w-full max-w-xl animate-fade-in"
      aria-labelledby="admin-pin-title"
      data-ocid="admin.pin_section"
    >
      <div className="rounded-xl border border-border bg-card p-8 shadow-subtle md:p-10">
        <div className="mb-6 flex items-center gap-3">
          <span className="flex h-12 w-12 items-center justify-center rounded-lg bg-primary/15 text-primary">
            <Lock className="h-6 w-6" aria-hidden="true" />
          </span>
          <div>
            <h2
              id="admin-pin-title"
              className="font-display text-2xl font-bold tracking-tight md:text-3xl"
            >
              Acceso de administrador
            </h2>
            <p className="text-sm text-muted-foreground">
              Solo el administrador puede modificar el catálogo compartido.
            </p>
          </div>
        </div>

        <form onSubmit={handleSubmit} className="flex flex-col gap-6">
          <AdminField
            id="admin.pin_input"
            label="PIN de administración"
            type="password"
            inputMode="numeric"
            autoComplete="current-password"
            autoFocus
            placeholder="••••"
            value={pin}
            onChange={(event) => setPin(event.target.value)}
            error={error ?? undefined}
            hint="El PIN lo define el administrador de pampaTv."
          />
          <Button
            type="submit"
            disabled={isVerifying}
            className="focus-tv h-14 rounded-lg bg-primary text-lg font-semibold text-primary-foreground transition-smooth hover:bg-primary/90"
            data-ocid="admin.pin_submit_button"
          >
            {isVerifying ? "Verificando…" : "Entrar"}
          </Button>
        </form>
      </div>
    </section>
  );
}
