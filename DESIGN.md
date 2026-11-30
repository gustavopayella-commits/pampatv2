# Design Brief

## Direction

pampaTv — a cinematic living-room IPTV console: warm amber ember on deep charcoal, built to be read from the couch.

## Tone

Premium modern broadcast — dark, high-contrast and calm, with a single warm accent that makes focus and favorites feel like a lit switch on a TV box.

## Differentiation

Every interactive element carries a thick amber focus ring with a soft glow and a slight lift, so D-pad position is unmistakable from 3 metres; channel cards read like broadcast tiles, not app widgets.

## Color Palette

| Token      | OKLCH (dark)     | Role                                        |
| ---------- | ---------------- | ------------------------------------------- |
| background | 0.14 0.006 50    | Warm near-black app canvas                  |
| foreground | 0.95 0.005 60    | Primary TV-scale text                       |
| card       | 0.19 0.007 50    | Channel cards, sidebar, panels              |
| primary    | 0.75 0.16 55     | Amber accent: focus, favorites, active nav  |
| accent     | 0.75 0.16 55     | Same amber for highlights & active states   |
| muted      | 0.24 0.008 50    | Inputs, secondary surfaces, inactive chips  |
| success    | 0.72 0.16 150    | Loaded/playback OK, engine status           |
| warning    | 0.80 0.15 78     | Retry notice, no-guide notice               |

Light mode mirrors these with warm off-white `:root` values; dark is the primary theme.

## Typography

- Display: Space Grotesk — wordmark, screen titles, channel names, big numbers.
- Body: Satoshi — labels, categories, form fields, programme text.
- Mono: Geist Mono — times, EPG clock, engine indicator, counts.
- Scale: hero `text-5xl md:text-7xl font-bold tracking-tight`, h2 `text-3xl md:text-4xl font-bold tracking-tight`, label `text-sm font-semibold tracking-widest uppercase text-muted-foreground`, body `text-base md:text-lg`.

## Elevation & Depth

Three layers: canvas `bg-cinema` vignette → `card` surfaces with `shadow-subtle` → focused/overlay elements with `shadow-elevated`/`shadow-overlay`; depth via tone steps and borders, never neon glow.

## Structural Zones

| Zone    | Background               | Border                | Notes                                          |
| ------- | ------------------------ | --------------------- | ---------------------------------------------- |
| Header  | `bg-card/95` backdrop    | `border-b border-border` | Wordmark left, Admin entry right, sticky      |
| Sidebar | `bg-sidebar`             | `border-r border-sidebar-border` | Category list, active amber left bar |
| Content | `bg-cinema`              | —                     | Channel grid, `p-8 md:p-12`, generous gaps     |
| Player  | full-bleed video         | —                     | Overlay gradient scrims top/bottom             |
| Drawer  | `bg-popover` + `shadow-overlay` | `border-l`      | Channel list for fast switching                |

## Spacing & Rhythm

TV spacing scale: screen padding `p-8 md:p-12`, section gaps `gap-8 md:gap-10`, grid gaps `gap-5 md:gap-6`, micro `gap-2/3`; large row heights (`h-14`) for remote hit targets.

## Component Patterns

- Buttons: `rounded-lg`, amber `bg-primary` for primary action, `bg-secondary` for ghost; focus uses `.focus-tv`.
- Cards: `rounded-xl bg-card border border-border shadow-subtle`, 16:9 logo tile, hover/focus lift.
- Badges: pill `rounded-full`, `bg-muted` neutral, amber for favorites, `success`/`warning` for status.
- Focus: `.focus-tv` utility — 3px amber ring, offset, glow, `scale-1.03`.

## Motion

- Entrance: screens `animate-fade-in` 0.35s; sidebar items `animate-slide-in-left`.
- Hover: `transition-smooth` on color, border, transform.
- Decorative: `animate-live-pulse` on the live/status dot only.

## Constraints

- Spanish UI throughout; TV-first, D-pad + arrow keys, touch still works.
- Never use raw color literals; semantic tokens only.
- No accounts/sign-in; admin is PIN-gated only.

## Signature Detail

The amber "ember focus" ring + lift on every reachable element — a single, consistent D-pad beacon that defines the whole product. Category: TV focus choreography.

## Screens & Spanish Copy

- **Inicio / Grilla**: header `pampaTv` + `Administración`; sidebar `Todos`, `Favoritos`, grupos de la lista; empty state `Aún no hay canales` / `Abrí el panel de administración para cargar una lista M3U.` Botón `Abrir administración`.
- **Reproductor**: overlay `Ahora: <canal>`, `Categoría`, programa actual; indicador `Motor: nativo` / `Motor: respaldo`; aviso `Reintentando con el motor de respaldo…`; drawer `Canales`.
- **Administración**: PIN `Ingresá el PIN de administración` / `Entrar`; form `URL de la lista M3U`, `URL de guía XMLTV (opcional)`, `User-Agent por defecto`, `Referer por defecto`, `Guardar lista`; resultado `Listo: N canales en M categorías`. Errores `PIN incorrecto`, `No se pudo descargar la lista`.
- **Guía (EPG)**: columnas `Ahora` / `A continuación` con horas en mono; estado sin guía `Esta lista no incluye guía de programación.` / `Agregá una URL XMLTV en la administración para ver la programación.`
