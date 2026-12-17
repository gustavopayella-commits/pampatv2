import { useEffect } from "react";

const FOCUSABLE_SELECTOR = [
  "a[href]",
  "button:not([disabled])",
  "input:not([disabled])",
  "select:not([disabled])",
  "textarea:not([disabled])",
  "[tabindex]:not([tabindex='-1'])",
].join(",");

const ARROW_KEYS = new Set(["ArrowUp", "ArrowDown", "ArrowLeft", "ArrowRight"]);

function isVisible(element: HTMLElement): boolean {
  const rect = element.getBoundingClientRect();
  return rect.width > 0 && rect.height > 0;
}

function focusables(): HTMLElement[] {
  return Array.from(
    document.querySelectorAll<HTMLElement>(FOCUSABLE_SELECTOR),
  ).filter(isVisible);
}

function centerOf(element: HTMLElement): { x: number; y: number } {
  const rect = element.getBoundingClientRect();
  return { x: rect.left + rect.width / 2, y: rect.top + rect.height / 2 };
}

/**
 * Elige el siguiente elemento en la dirección de la flecha usando geometría:
 * primero los que están en esa dirección, penalizando el desvío perpendicular.
 */
function findNext(
  current: HTMLElement,
  direction: string,
  candidates: HTMLElement[],
): HTMLElement | null {
  const origin = centerOf(current);
  let best: HTMLElement | null = null;
  let bestScore = Number.POSITIVE_INFINITY;

  for (const candidate of candidates) {
    if (candidate === current) continue;
    const point = centerOf(candidate);
    const dx = point.x - origin.x;
    const dy = point.y - origin.y;

    let primary = 0;
    let secondary = 0;
    if (direction === "ArrowRight") {
      primary = dx;
      secondary = Math.abs(dy);
    } else if (direction === "ArrowLeft") {
      primary = -dx;
      secondary = Math.abs(dy);
    } else if (direction === "ArrowDown") {
      primary = dy;
      secondary = Math.abs(dx);
    } else {
      primary = -dy;
      secondary = Math.abs(dx);
    }

    if (primary <= 4) continue;
    const score = primary + secondary * 2.2;
    if (score < bestScore) {
      bestScore = score;
      best = candidate;
    }
  }
  return best;
}

function scrollIntoView(element: HTMLElement) {
  element.scrollIntoView({
    block: "nearest",
    inline: "nearest",
    behavior: "smooth",
  });
}

/**
 * Navegación D-pad / teclado para TV: flechas mueven el foco entre elementos
 * enfocables, Enter activa el elemento enfocado y el foco siempre queda visible.
 * Los inputs de texto conservan las flechas para editar.
 */
export function useDpadNavigation(enabled = true) {
  useEffect(() => {
    if (!enabled) return;

    const onKeyDown = (event: KeyboardEvent) => {
      const target = event.target as HTMLElement | null;
      const isTextInput =
        target instanceof HTMLInputElement ||
        target instanceof HTMLTextAreaElement ||
        target?.isContentEditable === true;

      if (event.key === "Enter" && target && !isTextInput) {
        const active = document.activeElement as HTMLElement | null;
        if (
          active &&
          active !== document.body &&
          active.tagName !== "BUTTON" &&
          active.tagName !== "A"
        ) {
          event.preventDefault();
          active.click();
        }
        return;
      }

      if (!ARROW_KEYS.has(event.key) || isTextInput) return;

      const candidates = focusables();
      if (candidates.length === 0) return;

      const active = document.activeElement as HTMLElement | null;
      const current = active && candidates.includes(active) ? active : null;

      if (!current) {
        event.preventDefault();
        candidates[0].focus();
        scrollIntoView(candidates[0]);
        return;
      }

      const next = findNext(current, event.key, candidates);
      if (next) {
        event.preventDefault();
        next.focus();
        scrollIntoView(next);
      }
    };

    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [enabled]);
}
