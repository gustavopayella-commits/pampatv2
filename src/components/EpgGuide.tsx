import { useMemo, useState } from 'react';
import { Play } from 'lucide-react';
import type { Channel, EpgProgram } from '../types/iptv';
import { formatTimeClock, matchEpgToChannel } from '../utils/parsers';

interface EpgGuideProps {
  channels: Channel[];
  programs: EpgProgram[];
  onPlayChannel: (channel: Channel) => void;
}

export function EpgGuide({ channels, programs, onPlayChannel }: EpgGuideProps) {
  const [query, setQuery] = useState('');
  const now = Date.now();
  const windowStart = Math.floor(now / 3_600_000) * 3_600_000 - 30 * 60_000;
  const windowHours = 5;
  const windowEnd = windowStart + windowHours * 3_600_000;
  const totalMs = windowEnd - windowStart;

  const liveChannels = useMemo(() => {
    const q = query.trim().toLowerCase();
    return channels.filter(
      (c) =>
        !c.hidden &&
        c.kind === 'live' &&
        (!q || c.name.toLowerCase().includes(q) || c.group.toLowerCase().includes(q))
    );
  }, [channels, query]);

  const hourMarks = useMemo(
    () => Array.from({ length: windowHours }, (_, i) => windowStart + i * 3_600_000),
    [windowStart]
  );

  const nowPercent = Math.max(0, Math.min(100, ((now - windowStart) / totalMs) * 100));

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="font-display text-3xl font-bold text-white">Guía de programación EPG</h1>
          <p className="mt-1.5 text-sm text-slate-400">
            Programación XMLTV visual con asociación automática por tvg-id o nombre de canal.
          </p>
        </div>
        <div className="w-full sm:w-72">
          <label htmlFor="epg-search" className="sr-only">
            Filtrar canales en guía EPG
          </label>
          <input
            id="epg-search"
            type="text"
            placeholder="Filtrar canal o categoría…"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            className="w-full rounded-lg border border-white/10 bg-[#0D131E] px-3.5 py-2.5 text-sm text-white placeholder:text-slate-500 focus:border-[#00D4FF] focus:outline-none"
          />
        </div>
      </div>

      {/* Visual timeline */}
      <div className="overflow-x-auto rounded-xl border border-white/[0.08] bg-[#0B1018]">
        <div className="min-w-[820px]">
          {/* Time axis */}
          <div className="grid grid-cols-[200px_1fr] border-b border-white/[0.08] bg-[#0E1522]">
            <div className="px-4 py-3 text-xs font-medium text-slate-400">Canal</div>
            <div className="relative grid grid-cols-5">
              {hourMarks.map((mark) => (
                <div
                  key={mark}
                  className="tabular-nums border-l border-white/[0.06] px-3 py-3 font-mono text-xs text-slate-300"
                >
                  {formatTimeClock(mark)}
                </div>
              ))}
            </div>
          </div>

          {/* Rows */}
          <div className="divide-y divide-white/[0.06]">
            {liveChannels.map((ch) => {
              const norm = (s: string) => s.toLowerCase().replace(/[^a-z0-9]/g, '');
              const chProgs = programs.filter((p) => {
                const pn = norm(p.channelId);
                return ((ch.tvgId && pn === norm(ch.tvgId)) || pn === norm(ch.name)) && p.stop > windowStart && p.start < windowEnd;
              });
              const { current } = matchEpgToChannel(ch, programs, now);

              return (
                <div key={ch.id} className="grid grid-cols-[200px_1fr]">
                  <button
                    type="button"
                    onClick={() => onPlayChannel(ch)}
                    className="flex items-center justify-between gap-2 px-4 py-3 text-left transition-colors hover:bg-white/[0.04]"
                  >
                    <div className="min-w-0">
                      <div className="truncate text-sm font-semibold text-white">{ch.name}</div>
                      <div className="truncate text-[11px] text-slate-500">
                        {ch.group}
                        {current ? ` · Ahora` : ''}
                      </div>
                    </div>
                    <Play className="h-3.5 w-3.5 shrink-0 text-[#00FF87]" />
                  </button>

                  <div className="relative h-16 overflow-hidden border-l border-white/[0.06]">
                    {/* Current time vertical marker */}
                    <div
                      aria-hidden="true"
                      style={{ left: `${nowPercent}%` }}
                      className="pointer-events-none absolute inset-y-0 z-10 w-px bg-[#00D4FF]"
                    />

                    {chProgs.length === 0 ? (
                      <div className="flex h-full items-center px-4 text-xs text-slate-500">
                        Sin datos XMLTV asociados — importa un archivo XMLTV desde Listas IPTV.
                      </div>
                    ) : (
                      chProgs.map((p) => {
                        const left = Math.max(0, ((p.start - windowStart) / totalMs) * 100);
                        const right = Math.min(100, ((p.stop - windowStart) / totalMs) * 100);
                        const width = Math.max(4, right - left);
                        const isLive = p.start <= now && p.stop > now;
                        const progress = isLive
                          ? Math.max(0, Math.min(100, ((now - p.start) / (p.stop - p.start)) * 100))
                          : 0;

                        return (
                          <button
                            key={p.id}
                            type="button"
                            onClick={() => onPlayChannel(ch)}
                            style={{ left: `${left}%`, width: `${width}%` }}
                            title={`${p.title} (${formatTimeClock(p.start)}–${formatTimeClock(p.stop)}) — ${p.description}`}
                            className={`absolute bottom-1.5 top-1.5 overflow-hidden rounded-lg border px-2.5 text-left transition-colors ${
                              isLive
                                ? 'border-[#00FF87]/45 bg-[#00FF87]/10 hover:bg-[#00FF87]/16'
                                : 'border-white/[0.07] bg-[#101724] hover:border-[#00D4FF]/40'
                            }`}
                          >
                            <div className="truncate text-xs font-semibold text-white">{p.title}</div>
                            <div className="tabular-nums truncate font-mono text-[10px] text-slate-400">
                              {formatTimeClock(p.start)}–{formatTimeClock(p.stop)}
                            </div>
                            {isLive && (
                              <div className="mt-1 h-0.5 w-full overflow-hidden rounded-full bg-white/10">
                                <div className="h-full bg-[#00FF87]" style={{ width: `${progress}%` }} />
                              </div>
                            )}
                          </button>
                        );
                      })
                    )}
                  </div>
                </div>
              );
            })}
          </div>
        </div>
      </div>
    </div>
  );
}
