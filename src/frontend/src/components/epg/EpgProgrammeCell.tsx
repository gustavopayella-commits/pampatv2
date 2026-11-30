import type { EpgProgramme } from "@/backend";
import { formatClock } from "@/lib/time";
import { cn } from "@/lib/utils";

interface EpgProgrammeCellProps {
  programme: EpgProgramme | undefined;
  /** Etiqueta de la columna: "Ahora" o "A continuación". */
  label: string;
  /** Resalta la columna actual con el acento ámbar. */
  highlight?: boolean;
}

export function EpgProgrammeCell({
  programme,
  label,
  highlight = false,
}: EpgProgrammeCellProps) {
  return (
    <div className="flex min-w-0 flex-col gap-1">
      <span className="text-xs font-semibold uppercase tracking-widest text-muted-foreground">
        {label}
      </span>
      {programme ? (
        <>
          <span
            className={cn(
              "truncate font-body text-lg font-semibold leading-tight md:text-xl",
              highlight ? "text-foreground" : "text-foreground/90",
            )}
            title={programme.title}
          >
            {programme.title}
          </span>
          <span className="font-mono text-sm tabular-nums text-muted-foreground">
            {formatClock(programme.start)} – {formatClock(programme.stop)}
          </span>
        </>
      ) : (
        <>
          <span className="truncate font-body text-lg font-medium leading-tight text-muted-foreground md:text-xl">
            Sin información
          </span>
          <span className="font-mono text-sm tabular-nums text-muted-foreground/60">
            --:-- – --:--
          </span>
        </>
      )}
    </div>
  );
}
