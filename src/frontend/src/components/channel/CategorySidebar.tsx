import { cn } from "@/lib/utils";
import { LayoutGrid, Star } from "lucide-react";
import type { LucideIcon } from "lucide-react";

export interface CategoryEntry {
  /** "all" | "favorites" | id de categoría del backend. */
  key: string;
  label: string;
  count: number;
  icon?: LucideIcon;
}

interface CategorySidebarProps {
  entries: CategoryEntry[];
  activeKey: string;
  onSelect: (key: string) => void;
}

/**
 * Menú lateral de categorías para TV: filas altas (h-14), barra ámbar a la
 * izquierda en la activa y anillo de foco visible en cada fila.
 */
export function CategorySidebar({
  entries,
  activeKey,
  onSelect,
}: CategorySidebarProps) {
  return (
    <nav aria-label="Categorías" className="flex flex-col gap-1">
      <p className="px-3 pb-2 text-xs font-semibold uppercase tracking-widest text-muted-foreground">
        Categorías
      </p>
      {entries.map((entry, index) => {
        const active = entry.key === activeKey;
        const Icon = entry.icon;
        return (
          <button
            key={entry.key}
            type="button"
            onClick={() => onSelect(entry.key)}
            aria-current={active ? "true" : undefined}
            className={cn(
              "focus-tv group relative flex h-14 items-center gap-3 rounded-lg px-3 text-left transition-smooth animate-slide-in-left",
              active
                ? "bg-sidebar-accent text-sidebar-accent-foreground"
                : "text-sidebar-foreground/80 hover:bg-sidebar-accent/60 hover:text-sidebar-foreground",
            )}
            style={{ animationDelay: `${index * 30}ms` }}
            data-ocid={`sidebar.category.${index}`}
          >
            <span
              className={cn(
                "absolute left-0 top-1/2 h-8 w-1 -translate-y-1/2 rounded-full transition-smooth",
                active ? "bg-primary" : "bg-transparent",
              )}
              aria-hidden="true"
            />
            {Icon ? (
              <Icon
                className={cn(
                  "h-5 w-5 shrink-0",
                  active ? "text-primary" : "text-muted-foreground",
                )}
                aria-hidden="true"
              />
            ) : (
              <span
                className={cn(
                  "h-2 w-2 shrink-0 rounded-full",
                  active ? "bg-primary" : "bg-muted-foreground/50",
                )}
                aria-hidden="true"
              />
            )}
            <span className="min-w-0 flex-1 truncate text-base font-semibold">
              {entry.label}
            </span>
            <span className="font-mono text-xs text-muted-foreground">
              {entry.count}
            </span>
          </button>
        );
      })}
    </nav>
  );
}

export const ALL_CATEGORY: CategoryEntry = {
  key: "all",
  label: "Todos",
  count: 0,
  icon: LayoutGrid,
};

export const FAVORITES_CATEGORY: CategoryEntry = {
  key: "favorites",
  label: "Favoritos",
  count: 0,
  icon: Star,
};
