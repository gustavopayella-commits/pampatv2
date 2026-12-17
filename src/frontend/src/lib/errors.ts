/**
 * Traduce los errores del backend (variantes Candid y mensajes crudos) a
 * mensajes en español listos para mostrar en la interfaz.
 */

const RAW_MESSAGES: Record<string, string> = {
  "PIN incorrecto": "PIN incorrecto. Probá de nuevo.",
  "No se pudo descargar la lista":
    "No se pudo descargar la lista M3U. Revisá la URL.",
  "No se pudo descargar la guía":
    "No se pudo descargar la guía XMLTV. Revisá la URL.",
  "URL inválida": "La URL de la lista no es válida.",
  "Lista vacía": "La lista no contiene canales.",
};

const VARIANT_MESSAGES: Record<string, string> = {
  InvalidPin: "PIN incorrecto. Probá de nuevo.",
  WrongPin: "PIN incorrecto. Probá de nuevo.",
  Unauthorized: "PIN incorrecto. Probá de nuevo.",
  NotAuthorized: "PIN incorrecto. Probá de nuevo.",
  FetchFailed: "No se pudo descargar la lista M3U. Revisá la URL.",
  DownloadFailed: "No se pudo descargar la lista M3U. Revisá la URL.",
  ParseFailed: "La lista M3U no se pudo interpretar.",
  InvalidUrl: "La URL de la lista no es válida.",
  EmptyPlaylist: "La lista no contiene canales.",
  GuideFetchFailed: "No se pudo descargar la guía XMLTV. Revisá la URL.",
  NoGuide: "Esta lista no incluye guía de programación.",
  // Variantes de AdminError para listas M3U subidas y servidores Xtream.
  invalidPin: "PIN incorrecto. Probá de nuevo.",
  invalidUrl: "La URL de la lista no es válida.",
  downloadFailed: "No se pudo descargar la lista M3U. Revisá la URL.",
  parseFailed: "La lista M3U no se pudo interpretar.",
  tooLarge: "El archivo es demasiado grande para procesarlo.",
  emptyPlaylist: "La lista no contiene canales.",
  invalidM3uContent: "El archivo no es una lista M3U válida.",
  invalidXtreamUrl: "Ingresá una URL de servidor válida.",
  xtreamAuthFailed: "El servidor rechazó el usuario o la contraseña.",
  xtreamUnreachable: "No se pudo conectar con el servidor Xtream.",
  listNotFound: "La lista ya no existe.",
  tooManyLists: "Alcanzaste el máximo de listas.",
};

function variantTag(error: object): string | null {
  if (
    "__kind__" in error &&
    typeof (error as { __kind__: unknown }).__kind__ === "string"
  ) {
    return (error as { __kind__: string }).__kind__;
  }
  const keys = Object.keys(error).filter((key) => key !== "message");
  return keys.length === 1 ? keys[0] : null;
}

const FALLBACK_MESSAGE = "Ocurrió un error inesperado. Intentá de nuevo.";

/** Garantiza una oración legible en español: recorta y cae al fallback si queda vacía. */
function readable(text: string): string {
  const trimmed = text.trim();
  return trimmed.length > 0 ? trimmed : FALLBACK_MESSAGE;
}

export function toSpanishError(error: unknown): string {
  if (typeof error === "string") {
    return readable(RAW_MESSAGES[error] ?? error);
  }
  if (error && typeof error === "object") {
    const tag = variantTag(error);
    if (tag && VARIANT_MESSAGES[tag]) return VARIANT_MESSAGES[tag];
    const message = (error as { message?: unknown }).message;
    if (typeof message === "string" && message.trim().length > 0) {
      return readable(RAW_MESSAGES[message] ?? message);
    }
  }
  return FALLBACK_MESSAGE;
}

/** Indica si un resultado de administración representa un PIN rechazado. */
export function isPinError(error: unknown): boolean {
  if (!error || typeof error !== "object") return false;
  const tag = variantTag(error);
  return (
    tag === "InvalidPin" ||
    tag === "WrongPin" ||
    tag === "Unauthorized" ||
    tag === "NotAuthorized" ||
    tag === "invalidPin"
  );
}
