import { Link } from "@tanstack/react-router";
import { CalendarX2, Settings } from "lucide-react";

export function EpgNoGuideNotice() {
  return (
    <div
      className="animate-fade-in flex flex-col items-center justify-center rounded-2xl border border-warning/40 bg-card px-6 py-16 text-center shadow-subtle md:py-24"
      data-ocid="epg.no_guide_state"
    >
      <span className="flex h-20 w-20 items-center justify-center rounded-full bg-warning/15 text-warning">
        <CalendarX2 className="h-10 w-10" aria-hidden="true" />
      </span>
      <h2 className="mt-6 font-display text-2xl font-bold tracking-tight md:text-3xl">
        Esta lista no incluye guía de programación
      </h2>
      <p className="mt-3 max-w-xl text-balance text-base text-muted-foreground md:text-lg">
        El administrador puede agregar una URL de guía XMLTV en el panel de
        administración para ver la programación de cada canal.
      </p>
      <Link
        to="/admin"
        className="focus-tv mt-8 inline-flex h-14 items-center gap-2 rounded-lg bg-primary px-6 text-base font-semibold text-primary-foreground transition-smooth hover:brightness-110"
        data-ocid="epg.open_admin_button"
      >
        <Settings className="h-5 w-5" aria-hidden="true" />
        Abrir administración
      </Link>
    </div>
  );
}
