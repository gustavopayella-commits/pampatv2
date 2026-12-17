import type { ListResult, ParsedChannel } from "@/backend";
import { AdminField } from "@/components/admin/AdminField";
import { Button } from "@/components/ui/button";
import { isPinError, toSpanishError } from "@/lib/errors";
import { defaultListName, parseM3u } from "@/lib/m3u";
import { CheckCircle2, Upload, XCircle } from "lucide-react";
import { type ChangeEvent, type FormEvent, useRef, useState } from "react";

interface M3uUploadSectionProps {
  pin: string;
  onUpload: (input: {
    pin: string;
    name: string;
    channels: ParsedChannel[];
  }) => Promise<ListResult>;
  isUploading: boolean;
  onPinRejected: () => void;
}

interface UploadOutcome {
  ok: boolean;
  message: string;
  channelCount?: number;
}

/** Sube un archivo .m3u/.m3u8 desde el celular y lo agrega como una lista más. */
export function M3uUploadSection({
  pin,
  onUpload,
  isUploading,
  onPinRejected,
}: M3uUploadSectionProps) {
  const inputRef = useRef<HTMLInputElement>(null);
  const [file, setFile] = useState<File | null>(null);
  const [name, setName] = useState("");
  const [outcome, setOutcome] = useState<UploadOutcome | null>(null);

  function handleFileChange(event: ChangeEvent<HTMLInputElement>) {
    const selected = event.target.files?.[0] ?? null;
    setFile(selected);
    setOutcome(null);
    if (selected) setName(defaultListName(selected.name));
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!file) {
      setOutcome({ ok: false, message: "Elegí un archivo .m3u o .m3u8." });
      return;
    }
    setOutcome(null);

    let content: string;
    try {
      content = await file.text();
    } catch {
      setOutcome({
        ok: false,
        message: "No se pudo leer el archivo. Intentá de nuevo.",
      });
      return;
    }

    const parsed = parseM3u(content);
    if (!parsed.ok) {
      setOutcome({
        ok: false,
        message: "El archivo no es una lista M3U válida.",
      });
      return;
    }

    const listName = name.trim() || defaultListName(file.name);
    try {
      const result = await onUpload({
        pin,
        name: listName,
        channels: parsed.channels,
      });
      if (result.__kind__ === "ok") {
        setOutcome({
          ok: true,
          message: "Lista agregada correctamente.",
          channelCount: Number(result.ok.channelCount),
        });
        setFile(null);
        setName("");
        if (inputRef.current) inputRef.current.value = "";
      } else {
        if (isPinError(result.err)) onPinRejected();
        setOutcome({ ok: false, message: toSpanishError(result.err) });
      }
    } catch (error) {
      if (isPinError(error)) onPinRejected();
      setOutcome({ ok: false, message: toSpanishError(error) });
    }
  }

  return (
    <section
      className="animate-fade-in rounded-xl border border-border bg-card p-8 shadow-subtle md:p-10"
      aria-labelledby="admin-m3u-upload-title"
      data-ocid="admin.m3u_upload_section"
    >
      <div className="mb-6 flex items-center gap-3">
        <span className="flex h-12 w-12 items-center justify-center rounded-lg bg-primary/15 text-primary">
          <Upload className="h-6 w-6" aria-hidden="true" />
        </span>
        <div>
          <h2
            id="admin-m3u-upload-title"
            className="font-display text-2xl font-bold tracking-tight md:text-3xl"
          >
            Subir lista M3U
          </h2>
          <p className="text-sm text-muted-foreground">
            Elegí un archivo .m3u o .m3u8 desde tu celular. Se procesa en el
            navegador y se agrega como una lista más.
          </p>
        </div>
      </div>

      <form onSubmit={handleSubmit} className="flex flex-col gap-6">
        <div className="flex flex-col gap-2">
          <span className="text-sm font-semibold uppercase tracking-widest text-muted-foreground">
            Archivo M3U
          </span>
          <input
            ref={inputRef}
            id="admin.m3u_file_input"
            type="file"
            accept=".m3u,.m3u8,audio/x-mpegurl,application/vnd.apple.mpegurl"
            onChange={handleFileChange}
            className="focus-tv block w-full cursor-pointer rounded-lg border border-input bg-muted px-4 py-3 text-base text-foreground file:mr-4 file:rounded-md file:border-0 file:bg-primary file:px-4 file:py-2 file:text-sm file:font-semibold file:text-primary-foreground hover:file:bg-primary/90"
            data-ocid="admin.m3u_file_input"
          />
          <p className="text-sm text-muted-foreground">
            {file
              ? `Archivo elegido: ${file.name}`
              : "Todavía no elegiste un archivo."}
          </p>
        </div>

        <AdminField
          id="admin.m3u_name_input"
          label="Nombre de la lista"
          placeholder="Mi lista de canales"
          value={name}
          onChange={(event) => setName(event.target.value)}
          hint="Se completa con el nombre del archivo; podés cambiarlo."
        />

        <Button
          type="submit"
          disabled={isUploading}
          className="focus-tv h-14 rounded-lg bg-primary text-lg font-semibold text-primary-foreground transition-smooth hover:bg-primary/90"
          data-ocid="admin.m3u_upload_button"
        >
          {isUploading ? "Subiendo lista…" : "Subir lista"}
        </Button>
      </form>

      {outcome && (
        <output
          className={
            outcome.ok
              ? "mt-6 block rounded-lg border border-success/40 bg-success/10 p-5"
              : "mt-6 block rounded-lg border border-destructive/40 bg-destructive/10 p-5"
          }
          aria-live="polite"
          data-ocid={
            outcome.ok ? "admin.m3u_upload_success" : "admin.m3u_upload_error"
          }
        >
          <div className="flex items-start gap-3">
            {outcome.ok ? (
              <CheckCircle2
                className="mt-0.5 h-6 w-6 shrink-0 text-success"
                aria-hidden="true"
              />
            ) : (
              <XCircle
                className="mt-0.5 h-6 w-6 shrink-0 text-destructive"
                aria-hidden="true"
              />
            )}
            <div className="min-w-0">
              <p className="text-lg font-semibold text-foreground">
                {outcome.message}
              </p>
              {outcome.ok && outcome.channelCount !== undefined && (
                <p className="mt-2 font-mono text-base text-muted-foreground">
                  Canales cargados:{" "}
                  <strong className="text-xl text-foreground">
                    {outcome.channelCount}
                  </strong>
                </p>
              )}
            </div>
          </div>
        </output>
      )}
    </section>
  );
}
