import { useMemo, useState } from 'react';
import { CheckCircle2, Cpu, ShieldCheck, XCircle } from 'lucide-react';
import { EXTENSION_INVENTORY } from '../data/seedData';
import type { AppSettings } from '../types/iptv';
import { computeSha256Hex, detectDeviceCapabilities } from '../utils/device';

interface CompatibilityViewProps {
  settings: AppSettings;
  onUpdateSettings: (patch: Partial<AppSettings>) => void;
}

export function CompatibilityView({ settings, onUpdateSettings }: CompatibilityViewProps) {
  const report = useMemo(() => detectDeviceCapabilities(), []);
  const [hashInput, setHashInput] = useState('');
  const [expectedHash, setExpectedHash] = useState('');
  const [computedHash, setComputedHash] = useState('');

  const handleComputeText = async (val: string) => {
    setHashInput(val);
    if (!val.trim()) {
      setComputedHash('');
      return;
    }
    setComputedHash(await computeSha256Hex(val));
  };

  const handleVerifyFile = async (files: FileList | null) => {
    if (!files?.length) return;
    const buf = await files[0].arrayBuffer();
    setHashInput(`Archivo: ${files[0].name} (${files[0].size} bytes)`);
    setComputedHash(await computeSha256Hex(buf));
  };

  const hashMatches =
    computedHash &&
    expectedHash.trim() &&
    computedHash.toLowerCase() === expectedHash.trim().toLowerCase();

  const applyRecommended = () => {
    if (report.recommendedMode === 'Compatibilidad Baja RAM') {
      onUpdateSettings({
        lowRamMode: true,
        hardwareAcceleration: false,
        buffer: { ...settings.buffer, profile: 'fast' },
      });
    } else if (report.recommendedMode === '4K Estándar') {
      onUpdateSettings({
        lowRamMode: false,
        hardwareAcceleration: true,
        buffer: { ...settings.buffer, profile: 'stable' },
      });
    } else {
      onUpdateSettings({
        lowRamMode: false,
        hardwareAcceleration: true,
        buffer: { ...settings.buffer, profile: 'balanced' },
      });
    }
  };

  return (
    <div className="space-y-8">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="font-display text-3xl font-bold text-white">Compatibilidad y extensiones</h1>
          <p className="mt-1.5 text-sm text-slate-400">
            Detección automática de hardware, códecs, modo TV Box y verificación oficial de integridad SHA-256.
          </p>
        </div>
        <button
          type="button"
          onClick={applyRecommended}
          className="flex items-center gap-2 rounded-lg bg-[#00FF87] px-4 py-2.5 text-sm font-semibold text-[#05070B]"
        >
          <Cpu className="h-4 w-4" />
          Aplicar modo {report.recommendedMode}
        </button>
      </div>

      {/* Hardware summary strip */}
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <div className="rounded-xl border border-white/[0.08] bg-[#0D131E] p-4">
          <div className="text-xs text-slate-400">Arquitectura detectada</div>
          <div className="mt-1.5 font-display text-lg font-semibold text-white">{report.architectureHint}</div>
        </div>
        <div className="rounded-xl border border-white/[0.08] bg-[#0D131E] p-4">
          <div className="text-xs text-slate-400">RAM / Núcleos CPU</div>
          <div className="tabular-nums mt-1.5 font-display text-lg font-semibold text-white">
            {report.deviceMemoryGb ? `${report.deviceMemoryGb} GB` : 'Auto'} · {report.hardwareConcurrency} núcleos
          </div>
        </div>
        <div className="rounded-xl border border-white/[0.08] bg-[#0D131E] p-4">
          <div className="text-xs text-slate-400">Resolución máxima</div>
          <div className="tabular-nums mt-1.5 font-display text-lg font-semibold text-[#00D4FF]">
            {report.maxRecommendedRes}
          </div>
        </div>
        <div className="rounded-xl border border-white/[0.08] bg-[#0D131E] p-4">
          <div className="text-xs text-slate-400">WebGL / GPU</div>
          <div className="mt-1.5 truncate font-display text-sm font-semibold text-white" title={report.webglRenderer}>
            {report.webglSupported ? report.webglRenderer : 'Software'}
          </div>
        </div>
      </div>

      {/* Codec matrix */}
      <section className="rounded-xl border border-white/[0.08] bg-[#0D131E] p-6">
        <h2 className="font-display text-lg font-semibold text-white">Soporte de códecs en este dispositivo</h2>
        <div className="mt-4 overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead>
              <tr className="border-b border-white/[0.08] text-xs text-slate-400">
                <th className="py-2.5 pr-4 font-medium">Códec</th>
                <th className="py-2.5 pr-4 font-medium">Tipo</th>
                <th className="py-2.5 pr-4 font-medium">Estado en navegador</th>
                <th className="py-2.5 font-medium">Nota Android APK</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-white/[0.06]">
              {report.codecs.map((c) => (
                <tr key={c.name}>
                  <td className="py-3 pr-4 font-semibold text-white">{c.name}</td>
                  <td className="py-3 pr-4 text-xs capitalize text-slate-400">{c.category}</td>
                  <td className="py-3 pr-4">
                    <span className={`inline-flex items-center gap-1.5 text-xs font-medium ${c.supported ? 'text-[#00FF87]' : 'text-amber-400'}`}>
                      {c.supported ? <CheckCircle2 className="h-3.5 w-3.5" /> : <XCircle className="h-3.5 w-3.5" />}
                      {c.supported ? 'Compatible' : 'Alternativa software'}
                    </span>
                  </td>
                  <td className="py-3 text-xs text-slate-400">{c.note}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>

      {/* Official Extensions Inventory */}
      <section className="rounded-xl border border-white/[0.08] bg-[#0D131E] p-6">
        <h2 className="font-display text-lg font-semibold text-white">
          Componentes oficiales verificados (sin APK desconocidos)
        </h2>
        <p className="mt-1 text-xs text-slate-400">
          Todas las librerías de PaMpATv proceden de Google Maven, Maven Central o VideoLAN oficial.
        </p>
        <div className="mt-4 divide-y divide-white/[0.06]">
          {EXTENSION_INVENTORY.map((ext) => (
            <div key={ext.id} className="flex flex-wrap items-start justify-between gap-4 py-3.5">
              <div className="min-w-0 flex-1">
                <div className="flex flex-wrap items-center gap-2">
                  <span className="font-semibold text-white">{ext.name}</span>
                  <span className="font-mono text-xs text-[#00D4FF]">{ext.version}</span>
                </div>
                <p className="mt-1 text-xs text-slate-400">{ext.description}</p>
                <p className="mt-1 font-mono text-[11px] text-slate-500">
                  Origen: {ext.repository} · SHA-256: {ext.sha256.slice(0, 18)}…
                </p>
              </div>
              <span className="text-xs font-medium capitalize text-[#00FF87]">{ext.status}</span>
            </div>
          ))}
        </div>
      </section>

      {/* Real SHA-256 Integrity Checker */}
      <section className="rounded-xl border border-white/[0.08] bg-[#0D131E] p-6">
        <div className="flex items-center gap-2">
          <ShieldCheck className="h-5 w-5 text-[#00FF87]" />
          <h2 className="font-display text-lg font-semibold text-white">Verificador real de integridad SHA-256</h2>
        </div>
        <div className="mt-4 grid gap-4 md:grid-cols-2">
          <label className="text-xs text-slate-400">
            Texto o enlace a verificar
            <textarea
              rows={3}
              value={hashInput}
              onChange={(e) => void handleComputeText(e.target.value)}
              placeholder="Pega contenido de una lista o selecciona un archivo…"
              className="mt-1.5 w-full rounded-lg border border-white/10 bg-[#080C13] px-3 py-2 font-mono text-xs text-white focus:border-[#00D4FF] focus:outline-none"
            />
          </label>
          <div className="flex flex-col gap-3">
            <label className="text-xs text-slate-400">
              O selecciona un archivo local (.apk, .zip, .m3u, .xml)
              <input
                type="file"
                onChange={(e) => void handleVerifyFile(e.target.files)}
                className="mt-1.5 block w-full text-xs text-slate-300 file:mr-3 file:rounded-lg file:border-0 file:bg-[#151F30] file:px-3 file:py-2 file:text-xs file:font-medium file:text-white"
              />
            </label>
            <label className="text-xs text-slate-400">
              Hash SHA-256 esperado (opcional)
              <input
                type="text"
                value={expectedHash}
                onChange={(e) => setExpectedHash(e.target.value)}
                placeholder="Comparar huella hexadecimal…"
                className="mt-1.5 w-full rounded-lg border border-white/10 bg-[#080C13] px-3 py-2 font-mono text-xs text-white focus:border-[#00D4FF] focus:outline-none"
              />
            </label>
          </div>
        </div>
        {computedHash && (
          <div className="mt-4 rounded-lg border border-white/[0.08] bg-[#080C13] p-3">
            <div className="text-[11px] text-slate-400">SHA-256 calculado:</div>
            <div className="mt-1 break-all font-mono text-xs text-[#00D4FF]">{computedHash}</div>
            {expectedHash.trim() && (
              <div className={`mt-2 text-xs font-semibold ${hashMatches ? 'text-[#00FF87]' : 'text-rose-400'}`}>
                {hashMatches ? 'Verificado: las firmas SHA-256 coinciden exactamente.' : 'Advertencia: el hash NO coincide con el valor esperado.'}
              </div>
            )}
          </div>
        )}
      </section>
    </div>
  );
}
