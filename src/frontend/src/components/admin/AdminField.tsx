import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { cn } from "@/lib/utils";
import type { ComponentProps } from "react";

interface AdminFieldProps extends ComponentProps<"input"> {
  id: string;
  label: string;
  hint?: string;
  error?: string;
}

/** Campo de formulario TV-first: etiqueta grande, input alto y foco ámbar. */
export function AdminField({
  id,
  label,
  hint,
  error,
  className,
  ...props
}: AdminFieldProps) {
  const describedBy = [hint ? `${id}-hint` : null, error ? `${id}-error` : null]
    .filter(Boolean)
    .join(" ");

  return (
    <div className="flex flex-col gap-2">
      <Label
        htmlFor={id}
        className="text-sm font-semibold uppercase tracking-widest text-muted-foreground"
      >
        {label}
      </Label>
      <Input
        id={id}
        aria-invalid={error ? true : undefined}
        aria-describedby={describedBy || undefined}
        className={cn(
          "focus-tv h-14 rounded-lg border-input bg-muted px-4 text-lg text-foreground placeholder:text-muted-foreground/70",
          className,
        )}
        {...props}
      />
      {hint && !error && (
        <p id={`${id}-hint`} className="text-sm text-muted-foreground">
          {hint}
        </p>
      )}
      {error && (
        <p
          id={`${id}-error`}
          className="text-sm font-medium text-destructive"
          data-ocid={`${id}.error`}
        >
          {error}
        </p>
      )}
    </div>
  );
}
