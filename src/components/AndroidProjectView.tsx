import { useEffect, useState } from 'react';
import { Download, FileCode2, FolderArchive, Smartphone, Tv } from 'lucide-react';
import { PAMPATV_ASSETS } from '../data/seedData';

interface AndroidFileEntry {
  path: string;
  size: number;
}

export function AndroidProjectView() {
  const [files, setFiles] = useState<AndroidFileEntry[]>([]);
  const [selectedPath, setSelectedPath] = useState<string>('');
  const [fileContent, setFileContent] = useState<string>('');
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    fetch('/api/android-files')
      .then((r) => r.json())
      .then((data) => {
        const list = (data.files || []) as AndroidFileEntry[];
        setFiles(list);
        const preferred = list.find((f) => f.path.endsWith('HybridPlayerEngine.kt')) ?? list[0];
        if (preferred) setSelectedPath(preferred.path);
      })
      .finally(() => setLoading(false));
  }, []);

  useEffect(() => {
    if (!selectedPath) return;
    if (/\.(jpg|png|webp)$/i.test(selectedPath)) {
      setFileContent('Recurso gráfico binario incluido dentro de PaMpATv.zip.');
      return;
    }
    fetch(`/api/android-file?path=${encodeURIComponent(selectedPath)}`)
      .then((r) => r.text())
      .then(setFileContent)
      .catch(() => setFileContent('No se pudo cargar la vista previa de este archivo.'));
  }, [selectedPath]);

  const specs = [
    ['Nombre de la app', 'PaMpATv'],
    ['Min SDK', 'Android 9 (API 28)'],
    ['Target SDK', 'Android 15 (API 35)'],
    ['Arquitecturas', 'arm64-v8a · armeabi-v7a · x86 · x86_64 + APK Universal'],
    ['Interfaz TV y Móvil', 'Jetpack Compose + Material Design 3 + Leanback TV'],
    ['Motor Híbrido', 'AndroidX Media3 ExoPlayer 1.5.1 + LibVLC 3.6.0'],
    ['Base de datos / Red', 'Room Offline + Retrofit + OkHttp + WorkManager'],
    ['Dependencia Play Services', 'Ninguna (compatible con TV Box AOSP genéricos)'],
    ['Compilación CI/CD', 'GitHub Actions (.github/workflows/android-build.yml)'],
  ];

  return (
    <div className="space-y-8">
      <div className="flex flex-wrap items-center justify-between gap-6 rounded-xl border border-white/[0.08] bg-[#0D131E] p-6">
        <div className="flex items-center gap-5">
          <div className="h-20 w-20 shrink-0 overflow-hidden rounded-full border-2 border-[#00D4FF]/50 bg-white p-1">
            <img
              src={PAMPATV_ASSETS.logo}
              alt="Logo oficial PaMpATv"
              className="h-full w-full rounded-full object-cover"
            />
          </div>
          <div>
            <h1 className="font-display text-3xl font-bold text-white">PaMpATv.zip — GitHub Build Ready</h1>
            <p className="mt-1 max-w-2xl text-sm text-slate-400">
              Proyecto Android Kotlin listo para compilar APK en GitHub Actions (sin listas libres precargadas, panel de listas protegido con contraseña y tu logo oficial PaMpATv).
            </p>
          </div>
        </div>
        <div className="flex flex-wrap gap-3">
          <a
            href="/api/download/pampatv-zip?includeWeb=1"
            download="PaMpATv.zip"
            className="flex items-center gap-2 rounded-lg bg-[#00FF87] px-5 py-3 text-sm font-semibold text-[#05070B] transition-opacity hover:opacity-90"
          >
            <Download className="h-4 w-4" />
            Descargar PaMpATv.zip completo
          </a>
          <a
            href="/api/download/pampatv-zip?includeWeb=0"
            download="PaMpATv-Android.zip"
            className="flex items-center gap-2 rounded-lg border border-white/15 bg-white/[0.04] px-4 py-3 text-sm font-medium text-white hover:bg-white/[0.08]"
          >
            <FolderArchive className="h-4 w-4 text-[#00D4FF]" />
            Solo Android Kotlin
          </a>
        </div>
      </div>

      {/* Specs Table */}
      <div className="grid gap-6 lg:grid-cols-2">
        <section className="rounded-xl border border-white/[0.08] bg-[#0D131E] p-6">
          <div className="flex items-center gap-2">
            <Tv className="h-5 w-5 text-[#00D4FF]" />
            <h2 className="font-display text-lg font-semibold text-white">Configuración técnica Android</h2>
          </div>
          <dl className="mt-4 divide-y divide-white/[0.06] text-sm">
            {specs.map(([k, v]) => (
              <div key={k} className="flex flex-wrap justify-between gap-2 py-2.5">
                <dt className="text-slate-400">{k}</dt>
                <dd className="text-right font-medium text-white">{v}</dd>
              </div>
            ))}
          </dl>
        </section>

        <section className="rounded-xl border border-white/[0.08] bg-[#0D131E] p-6">
          <div className="flex items-center gap-2">
            <Smartphone className="h-5 w-5 text-[#00FF87]" />
            <h2 className="font-display text-lg font-semibold text-white">Dispositivos compatibles</h2>
          </div>
          <ul className="mt-4 grid grid-cols-1 gap-2.5 text-sm text-slate-300 sm:grid-cols-2">
            {[
              'Android TV oficial',
              'Google TV integrado',
              'Chromecast con Google TV',
              'Xiaomi TV Box',
              'TV Box Android genéricos',
              'Dispositivos AOSP sin GMS',
              'Tablets Android 9–15',
              'Teléfonos móviles Android',
            ].map((dev) => (
              <li key={dev} className="border-b border-white/[0.05] pb-2">
                {dev}
              </li>
            ))}
          </ul>
          <p className="mt-4 text-xs text-slate-500">
            Control remoto completo: flechas DPAD, OK, Atrás, Home, Volumen, CH+/CH-, acceso rápido a Favoritos y foco visual verde neón.
          </p>
        </section>
      </div>

      {/* Real Android Project File Explorer */}
      <section className="overflow-hidden rounded-xl border border-white/[0.08] bg-[#0B1018]">
        <div className="flex items-center justify-between border-b border-white/[0.08] px-5 py-3.5">
          <div className="flex items-center gap-2">
            <FileCode2 className="h-4 w-4 text-[#00D4FF]" />
            <h2 className="font-display text-base font-semibold text-white">
              Archivos incluidos en android-project/ ({files.length})
            </h2>
          </div>
          <span className="font-mono text-xs text-slate-500 truncate max-w-[300px]">{selectedPath}</span>
        </div>
        <div className="grid min-h-[360px] lg:grid-cols-[300px_1fr]">
          <div className="max-h-[420px] overflow-y-auto border-b border-white/[0.08] p-2 lg:border-b-0 lg:border-r">
            {loading ? (
              <p className="p-3 text-xs text-slate-500">Cargando árbol de archivos…</p>
            ) : (
              files.map((f) => (
                <button
                  key={f.path}
                  type="button"
                  onClick={() => setSelectedPath(f.path)}
                  className={`mb-0.5 flex w-full items-center justify-between gap-2 rounded-lg px-3 py-2 text-left text-xs transition-colors ${
                    selectedPath === f.path
                      ? 'bg-[#00FF87]/12 text-[#00FF87]'
                      : 'text-slate-300 hover:bg-white/[0.04]'
                  }`}
                >
                  <span className="truncate font-mono">{f.path}</span>
                  <span className="tabular-nums shrink-0 text-[10px] text-slate-500">
                    {(f.size / 1024).toFixed(1)} KB
                  </span>
                </button>
              ))
            )}
          </div>
          <pre className="max-h-[420px] overflow-auto bg-[#05070B] p-4 font-mono text-xs leading-relaxed text-slate-200">
            <code>{fileContent}</code>
          </pre>
        </div>
      </section>
    </div>
  );
}
