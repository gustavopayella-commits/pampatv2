import type { PinResult } from "@/backend";
import { AdminField } from "@/components/admin/AdminField";
import { Button } from "@/components/ui/button";
import { isPinError, toSpanishError } from "@/lib/errors";
import { KeyRound } from "lucide-react";
import { type FormEvent, useState } from "react";

interface PinChangeSectionProps {
  onChangePin: (currentPin: string, newPin: string) => Promise<PinResult>;
  isChanging: boolean;
  onPinRejected: () => void;
}

/** Sección secundaria: cambiar el PIN de administración. */
export function PinChangeSection({
  onChangePin,
  isChanging,
  onPinRejected,
}: PinChangeSectionProps) {
  const [currentPin, setCurrentPin] = useState("");
  const [newPin, setNewPin] = useState("");
  const [feedback, setFeedback] = useState<{
    ok: boolean;
    message: string;
  } | null>(null);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (currentPin.trim().length === 0 || newPin.trim().length === 0) {
      setFeedback({
        ok: false,
        message: "Completá el PIN actual y el nuevo PIN.",
      });
      return;
    }
    setFeedback(null);
    try {
      const result = await onChangePin(currentPin.trim(), newPin.trim());
      if (result.__kind__ === "ok") {
        setFeedback({ ok: true, message: "PIN actualizado correctamente." });
        setCurrentPin("");
        setNewPin("");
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
      className="rounded-xl border border-border bg-card p-8 shadow-subtle"
      aria-labelledby="admin-pin-change-title"
      data-ocid="admin.pin_change_section"
    >
      <div className="mb-6 flex items-center gap-3">
        <span className="flex h-10 w-10 items-center justify-center rounded-lg bg-muted text-muted-foreground">
          <KeyRound className="h-5 w-5" aria-hidden="true" />
        </span>
        <h2
          id="admin-pin-change-title"
          className="font-display text-xl font-bold tracking-tight"
        >
          Cambiar PIN
        </h2>
      </div>

      <form onSubmit={handleSubmit} className="flex flex-col gap-5">
        <div className="grid gap-5 md:grid-cols-2">
          <AdminField
            id="admin.current_pin_input"
            label="PIN actual"
            type="password"
            inputMode="numeric"
            autoComplete="current-password"
            value={currentPin}
            onChange={(event) => setCurrentPin(event.target.value)}
          />
          <AdminField
            id="admin.new_pin_input"
            label="Nuevo PIN"
            type="password"
            inputMode="numeric"
            autoComplete="new-password"
            value={newPin}
            onChange={(event) => setNewPin(event.target.value)}
          />
        </div>
        <Button
          type="submit"
          variant="secondary"
          disabled={isChanging}
          className="focus-tv h-12 self-start rounded-lg px-6 text-base font-semibold transition-smooth"
          data-ocid="admin.change_pin_button"
        >
          {isChanging ? "Actualizando…" : "Cambiar PIN"}
        </Button>
      </form>

      {feedback && (
        <output
          className={
            feedback.ok
              ? "mt-4 block text-base font-medium text-success"
              : "mt-4 block text-base font-medium text-destructive"
          }
          aria-live="polite"
          data-ocid={
            feedback.ok
              ? "admin.pin_change_success_state"
              : "admin.pin_change_error_state"
          }
        >
          {feedback.message}
        </output>
      )}
    </section>
  );
}
