/**
 * Los timestamps del backend son nanosegundos (bigint). Convertir siempre
 * por acá antes de tocar `Date`.
 */
export function timestampToDate(
  timestamp: bigint | number | undefined | null,
): Date | null {
  if (timestamp === undefined || timestamp === null) return null;
  const ms =
    typeof timestamp === "bigint" ? Number(timestamp / 1_000_000n) : timestamp;
  const date = new Date(ms);
  return Number.isNaN(date.getTime()) ? null : date;
}

const timeFormatter = new Intl.DateTimeFormat("es-AR", {
  hour: "2-digit",
  minute: "2-digit",
  hour12: false,
});

const dateTimeFormatter = new Intl.DateTimeFormat("es-AR", {
  day: "2-digit",
  month: "short",
  hour: "2-digit",
  minute: "2-digit",
  hour12: false,
});

export function formatClock(
  timestamp: bigint | number | undefined | null,
): string {
  const date = timestampToDate(timestamp);
  return date ? timeFormatter.format(date) : "--:--";
}

export function formatDateTime(
  timestamp: bigint | number | undefined | null,
): string {
  const date = timestampToDate(timestamp);
  return date ? dateTimeFormatter.format(date) : "—";
}
