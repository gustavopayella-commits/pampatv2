import { cn } from "@/lib/utils";
import { Link } from "@tanstack/react-router";
import { Settings } from "lucide-react";
import type { ReactNode } from "react";

interface LayoutProps {
  children: ReactNode;
  /** Contenido del menú lateral (categorías). */
  sidebar?: ReactNode;
  /** Oculta el sidebar en pantallas a pantalla completa (reproductor). */
  hideSidebar?: boolean;
}

export function Layout({
  children,
  sidebar,
  hideSidebar = false,
}: LayoutProps) {
  return (
    <div className="flex min-h-screen flex-col bg-cinema text-foreground">
      <header className="sticky top-0 z-30 border-b border-border bg-card/95 backdrop-blur supports-[backdrop-filter]:bg-card/80">
        <div className="flex h-20 items-center justify-between px-6 md:px-10">
          <Link
            to="/"
            className="focus-tv flex items-center gap-2 rounded-lg px-2 py-1"
            aria-label="pampaTv, ir al inicio"
            data-ocid="nav.home_link"
          >
            <span className="font-display text-3xl font-bold tracking-tight text-foreground md:text-4xl">
              pampa<span className="text-primary">Tv</span>
            </span>
            <span
              className="mb-4 h-2 w-2 rounded-full bg-primary shadow-[0_0_12px_2px_oklch(var(--primary)/0.7)]"
              aria-hidden="true"
            />
          </Link>

          <nav
            className="flex items-center gap-2"
            aria-label="Navegación principal"
          >
            <Link
              to="/guia"
              className="focus-tv hidden h-12 items-center rounded-lg px-4 text-sm font-semibold text-muted-foreground transition-smooth hover:text-foreground sm:inline-flex"
              activeProps={{ className: "text-foreground" }}
              data-ocid="nav.guide_link"
            >
              Guía
            </Link>
            <Link
              to="/admin"
              className="focus-tv inline-flex h-12 items-center gap-2 rounded-lg px-4 text-sm font-semibold text-muted-foreground transition-smooth hover:bg-secondary hover:text-foreground"
              activeProps={{ className: "text-foreground" }}
              data-ocid="nav.admin_link"
            >
              <Settings className="h-4 w-4" aria-hidden="true" />
              Administración
            </Link>
          </nav>
        </div>
      </header>

      <div className="flex flex-1">
        {!hideSidebar && sidebar && (
          <aside
            className="hidden w-64 shrink-0 border-r border-sidebar-border bg-sidebar md:block"
            aria-label="Categorías"
            data-ocid="sidebar.panel"
          >
            <div className="sticky top-20 max-h-[calc(100vh-5rem)] overflow-y-auto p-4">
              {sidebar}
            </div>
          </aside>
        )}
        <main
          className={cn("min-w-0 flex-1", hideSidebar ? "" : "p-6 md:p-10")}
          data-ocid="main.content"
        >
          {children}
        </main>
      </div>

      <footer className="border-t border-border bg-card/60 px-6 py-4 text-center text-xs text-muted-foreground md:px-10">
        <a
          href={`https://caffeine.ai?utm_source=caffeine-footer&utm_medium=referral&utm_content=${encodeURIComponent(
            typeof window !== "undefined" ? window.location.hostname : "",
          )}`}
          target="_blank"
          rel="noreferrer"
          className="focus-tv rounded transition-smooth hover:text-foreground"
        >
          © {new Date().getFullYear()}. Built with love using caffeine.ai
        </a>
      </footer>
    </div>
  );
}
