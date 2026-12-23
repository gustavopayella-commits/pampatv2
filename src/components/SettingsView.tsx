import { RotateCcw } from 'lucide-react';
import type { AppSettings, AspectRatioMode, BufferProfile, PlayerEngine } from '../types/iptv';
import { computeBufferConfig } from '../utils/parsers';

interface SettingsViewProps {
  settings: AppSettings;
  onUpdateSettings: (patch: Partial<AppSettings>) => void;
  onResetAll: () => void;
}

export function SettingsView({ settings, onUpdateSettings, onResetAll }: SettingsViewProps) {
  const activeBuf = computeBufferConfig(settings.buffer);

  const profiles: { id: BufferProfile; title: string; desc: string }[] = [
    { id: 'fast', title: 'Rápido', desc: 'Prioridad al cambio instantáneo de canal (búfer 4–12 s).' },
    { id: 'balanced', title: 'Equilibrado', desc: 'Estabilidad y velocidad balanceadas (búfer 10–30 s).' },
    { id: 'stable', title: 'Estable', desc: 'Búfer amplio para conexiones inestables (24–60 s).' },
    { id: 'custom', title: 'Personalizado', desc: 'Ajuste manual de tiempos, búfer y reintentos.' },
  ];

  const Toggle = ({
    label,
    desc,
    checked,
    onChange,
  }: {
    label: string;
    desc: string;
    checked: boolean;
    onChange: (val: boolean) => void;
  }) => (
    <label className="flex cursor-pointer items-start justify-between gap-4 py-3.5">
      <div>
        <div className="text-sm font-medium text-white">{label}</div>
        <div className="mt-0.5 text-xs text-slate-400">{desc}</div>
      </div>
      <input
        type="checkbox"
        checked={checked}
        onChange={(e) => onChange(e.target.checked)}
        className="mt-1 h-5 w-5 shrink-0 rounded accent-[#00FF87]"
      />
    </label>
  );

  return (
    <div className="space-y-8">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="font-display text-3xl font-bold text-white">Configuración avanzada</h1>
          <p className="mt-1.5 text-sm text-slate-400">
            Ajusta el motor híbrido, el búfer inteligente, la compatibilidad para TV Box y la recuperación ante cortes.
          </p>
        </div>
        <button
          type="button"
          onClick={onResetAll}
          className="flex items-center gap-2 rounded-lg border border-white/15 bg-white/[0.04] px-4 py-2 text-xs font-medium text-slate-200 hover:bg-white/[0.08]"
        >
          <RotateCcw className="h-3.5 w-3.5" />
          Vaciar listas y restablecer
        </button>
      </div>

      {/* Buffer Profiles */}
      <section className="rounded-xl border border-white/[0.08] bg-[#0D131E] p-6">
        <div className="flex flex-wrap items-baseline justify-between gap-2">
          <h2 className="font-display text-lg font-semibold text-white">Perfil de búfer inteligente</h2>
          <span className="tabular-nums font-mono text-xs text-[#00D4FF]">
            {activeBuf.label}: {activeBuf.minBufferSec}–{activeBuf.maxBufferSec} s · {activeBuf.maxRetries} reintentos
          </span>
        </div>

        <div className="mt-4 grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
          {profiles.map((p) => {
            const selected = settings.buffer.profile === p.id;
            return (
              <button
                key={p.id}
                type="button"
                onClick={() => onUpdateSettings({ buffer: { ...settings.buffer, profile: p.id } })}
                className={`rounded-xl border p-4 text-left transition-colors ${
                  selected
                    ? 'border-[#00FF87]/50 bg-[#00FF87]/10'
                    : 'border-white/[0.08] bg-[#080C13] hover:border-white/20'
                }`}
              >
                <div className={`font-display text-sm font-semibold ${selected ? 'text-[#00FF87]' : 'text-white'}`}>
                  {p.title}
                </div>
                <p className="mt-1 text-xs text-slate-400">{p.desc}</p>
              </button>
            );
          })}
        </div>

        {settings.buffer.profile === 'custom' && (
          <div className="mt-5 grid gap-4 border-t border-white/[0.06] pt-5 sm:grid-cols-2 lg:grid-cols-4">
            <label className="text-xs text-slate-400">
              Búfer mínimo ({settings.buffer.customMinBufferSec} s)
              <input
                type="range"
                min={2}
                max={45}
                value={settings.buffer.customMinBufferSec}
                onChange={(e) =>
                  onUpdateSettings({
                    buffer: { ...settings.buffer, customMinBufferSec: Number(e.target.value) },
                  })
                }
                className="mt-2 w-full accent-[#00FF87]"
              />
            </label>
            <label className="text-xs text-slate-400">
              Búfer máximo ({settings.buffer.customMaxBufferSec} s)
              <input
                type="range"
                min={10}
                max={120}
                value={settings.buffer.customMaxBufferSec}
                onChange={(e) =>
                  onUpdateSettings({
                    buffer: { ...settings.buffer, customMaxBufferSec: Number(e.target.value) },
                  })
                }
                className="mt-2 w-full accent-[#00FF87]"
              />
            </label>
            <label className="text-xs text-slate-400">
              Tiempo de espera ({settings.buffer.customTimeoutSec} s)
              <input
                type="range"
                min={5}
                max={45}
                value={settings.buffer.customTimeoutSec}
                onChange={(e) =>
                  onUpdateSettings({
                    buffer: { ...settings.buffer, customTimeoutSec: Number(e.target.value) },
                  })
                }
                className="mt-2 w-full accent-[#00D4FF]"
              />
            </label>
            <label className="text-xs text-slate-400">
              Reintentos ({settings.buffer.customRetries})
              <input
                type="range"
                min={1}
                max={12}
                value={settings.buffer.customRetries}
                onChange={(e) =>
                  onUpdateSettings({
                    buffer: { ...settings.buffer, customRetries: Number(e.target.value) },
                  })
                }
                className="mt-2 w-full accent-[#00D4FF]"
              />
            </label>
          </div>
        )}
      </section>

      <div className="grid gap-6 lg:grid-cols-2">
        <section className="rounded-xl border border-white/[0.08] bg-[#0D131E] p-6">
          <h2 className="font-display text-lg font-semibold text-white">Motor de reproducción</h2>
          <div className="mt-4 grid gap-4 sm:grid-cols-2">
            <label className="text-xs text-slate-400">
              Reproductor preferido
              <select
                value={settings.preferredEngine}
                onChange={(e) => onUpdateSettings({ preferredEngine: e.target.value as PlayerEngine })}
                className="mt-1.5 w-full rounded-lg border border-white/10 bg-[#080C13] px-3 py-2.5 text-sm text-white"
              >
                <option value="auto">Automático (Media3 / HLS.js)</option>
                <option value="hlsjs">HLS.js</option>
                <option value="native">Nativo HTML5</option>
                <option value="media3">Media3 ExoPlayer (APK)</option>
                <option value="libvlc">LibVLC (APK fallback)</option>
              </select>
            </label>
            <label className="text-xs text-slate-400">
              Relación de aspecto por defecto
              <select
                value={settings.defaultAspectRatio}
                onChange={(e) => onUpdateSettings({ defaultAspectRatio: e.target.value as AspectRatioMode })}
                className="mt-1.5 w-full rounded-lg border border-white/10 bg-[#080C13] px-3 py-2.5 text-sm text-white"
              >
                <option value="contain">Ajustar (original)</option>
                <option value="cover">Rellenar pantalla</option>
                <option value="fill">Estirar</option>
                <option value="16:9">Forzar 16:9</option>
                <option value="4:3">Forzar 4:3</option>
              </select>
            </label>
          </div>
          <div className="mt-4 divide-y divide-white/[0.06]">
            <Toggle
              label="Cambio automático de motor ante fallos"
              desc="Alterna entre Media3/HLS.js y Nativo/LibVLC cuando un enlace falla."
              checked={settings.autoFallbackEngine}
              onChange={(v) => onUpdateSettings({ autoFallbackEngine: v })}
            />
            <Toggle
              label="Reconexión automática progresiva"
              desc="Recupera la señal ante microcortes o latencia alta sin cerrar el reproductor."
              checked={settings.autoReconnect}
              onChange={(v) => onUpdateSettings({ autoReconnect: v })}
            />
            <Toggle
              label="Calidad adaptativa (ABR)"
              desc="Ajusta la resolución dinámicamente según el ancho de banda real."
              checked={settings.adaptiveQuality}
              onChange={(v) => onUpdateSettings({ adaptiveQuality: v })}
            />
          </div>
        </section>

        <section className="rounded-xl border border-white/[0.08] bg-[#0D131E] p-6">
          <h2 className="font-display text-lg font-semibold text-white">TV Box y hardware</h2>
          <div className="mt-4 divide-y divide-white/[0.06]">
            <Toggle
              label="Aceleración por hardware"
              desc="Usa decodificación GPU/MediaCodec cuando el dispositivo lo permite."
              checked={settings.hardwareAcceleration}
              onChange={(v) => onUpdateSettings({ hardwareAcceleration: v })}
            />
            <Toggle
              label="Modo compatibilidad baja RAM (TV Box)"
              desc="Desactiva transformaciones 3D pesadas y sombras para evitar cierres inesperados."
              checked={settings.lowRamMode}
              onChange={(v) => onUpdateSettings({ lowRamMode: v })}
            />
            <Toggle
              label="Foco resaltado para control remoto DPAD"
              desc="Facilita navegación con flechas, OK, Atrás y CH+/CH- a distancia de televisor."
              checked={settings.remoteFriendlyFocus}
              onChange={(v) => onUpdateSettings({ remoteFriendlyFocus: v })}
            />
          </div>
          <label className="mt-4 block text-xs text-slate-400">
            Actualización automática de guía EPG (horas)
            <input
              type="number"
              min={1}
              max={48}
              value={settings.epgAutoRefreshHours}
              onChange={(e) => onUpdateSettings({ epgAutoRefreshHours: Number(e.target.value) })}
              className="mt-1.5 w-32 rounded-lg border border-white/10 bg-[#080C13] px-3 py-2 font-mono text-sm text-white tabular-nums"
            />
          </label>
        </section>
      </div>
    </div>
  );
}
