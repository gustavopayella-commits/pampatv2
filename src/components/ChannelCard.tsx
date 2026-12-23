import { useState } from 'react';
import { Eye, EyeOff, Heart, Play, Radio, Tv } from 'lucide-react';
import type { Channel, EpgProgram } from '../types/iptv';
import { PAMPATV_ASSETS } from '../data/seedData';
import { formatTimeClock } from '../utils/parsers';

interface ChannelCardProps {
  channel: Channel;
  isFavorite: boolean;
  isDuplicate?: boolean;
  currentProgram?: EpgProgram | null;
  onPlay: (channel: Channel) => void;
  onToggleFavorite: (channelId: string) => void;
  onToggleHide?: (channelId: string) => void;
}

export function ChannelCard({
  channel,
  isFavorite,
  isDuplicate,
  currentProgram,
  onPlay,
  onToggleFavorite,
  onToggleHide,
}: ChannelCardProps) {
  const [imgFailed, setImgFailed] = useState(false);

  const fallbackImg =
    channel.fallbackBackdrop === 'sports'
      ? PAMPATV_ASSETS.sports
      : channel.fallbackBackdrop === 'cinema'
        ? PAMPATV_ASSETS.cinema
        : channel.fallbackBackdrop === 'hero'
          ? PAMPATV_ASSETS.hero
          : null;

  const hasValidLogo = Boolean(channel.logo && !imgFailed);

  return (
    <article className="tv-card group flex flex-col overflow-hidden rounded-xl border border-white/[0.08] bg-[#0D131E] hover:bg-[#111927]">
      <button
        type="button"
        data-focusable="true"
        onClick={() => onPlay(channel)}
        aria-label={`Reproducir ${channel.name}`}
        className="relative block aspect-video w-full overflow-hidden bg-[#070B12] text-left focus-visible:outline-none"
      >
        {hasValidLogo ? (
          <img
            src={channel.logo}
            alt={channel.name}
            referrerPolicy="no-referrer"
            onError={() => setImgFailed(true)}
            className="h-full w-full object-contain bg-[#090E17] p-6 transition-transform duration-300 group-hover:scale-105"
          />
        ) : fallbackImg ? (
          <>
            <img
              src={fallbackImg}
              alt={channel.name}
              referrerPolicy="no-referrer"
              className="h-full w-full object-cover object-center opacity-80 transition-transform duration-300 group-hover:scale-105"
            />
            {channel.fallbackBackdrop === 'hero' && (
              <div
                aria-hidden="true"
                className="pointer-events-none absolute inset-0"
                style={{
                  background:
                    'radial-gradient(ellipse 45% 45% at 92% 95%, #05070B 45%, transparent 100%)',
                }}
              />
            )}
          </>
        ) : (
          <div className="flex h-full w-full items-center justify-center bg-gradient-to-br from-[#0B1626] via-[#09121B] to-[#081F1A]">
            {channel.kind === 'live' ? (
              <Radio className="h-9 w-9 text-[#00D4FF]/60" aria-hidden="true" />
            ) : (
              <Tv className="h-9 w-9 text-[#00FF87]/60" aria-hidden="true" />
            )}
          </div>
        )}

        <div className="absolute inset-0 bg-gradient-to-t from-[#05070B] via-[#05070B]/25 to-transparent" />

        <span className="tabular-nums absolute left-3 top-3 font-mono text-[11px] font-medium text-white/90 drop-shadow">
          {String(channel.number).padStart(2, '0')}
        </span>

        <span className="absolute inset-0 flex items-center justify-center opacity-0 transition-opacity duration-200 group-hover:opacity-100 group-focus-visible:opacity-100">
          <span className="flex h-12 w-12 items-center justify-center rounded-full bg-[#00FF87] text-[#05070B] shadow-lg shadow-[#00FF87]/35">
            <Play className="ml-0.5 h-5 w-5 fill-current" aria-hidden="true" />
          </span>
        </span>

        {currentProgram && (
          <div className="absolute bottom-2.5 left-3 right-3 truncate text-xs font-medium text-white/90">
            {currentProgram.title}
          </div>
        )}
      </button>

      <div className="flex flex-1 flex-col justify-between gap-2 p-3.5">
        <div className="min-w-0">
          <div className="flex items-start justify-between gap-2">
            <button
              type="button"
              onClick={() => onPlay(channel)}
              className="truncate text-left font-display text-[15px] font-semibold text-slate-100 transition-colors hover:text-[#00FF87] focus-visible:outline-none focus-visible:text-[#00FF87]"
            >
              {channel.name}
            </button>
            <div className="flex shrink-0 items-center gap-1">
              <button
                type="button"
                aria-label={isFavorite ? `Quitar ${channel.name} de favoritos` : `Agregar ${channel.name} a favoritos`}
                onClick={() => onToggleFavorite(channel.id)}
                className={`flex h-8 w-8 items-center justify-center rounded-lg transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#00FF87] ${
                  isFavorite
                    ? 'text-[#00FF87] bg-[#00FF87]/10'
                    : 'text-slate-400 hover:bg-white/5 hover:text-white'
                }`}
              >
                <Heart className={`h-4 w-4 ${isFavorite ? 'fill-current' : ''}`} aria-hidden="true" />
              </button>
              {onToggleHide && (
                <button
                  type="button"
                  aria-label={channel.hidden ? `Mostrar ${channel.name}` : `Ocultar ${channel.name}`}
                  onClick={() => onToggleHide(channel.id)}
                  className="flex h-8 w-8 items-center justify-center rounded-lg text-slate-400 transition-colors hover:bg-white/5 hover:text-white focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#00FF87]"
                >
                  {channel.hidden ? (
                    <Eye className="h-4 w-4" aria-hidden="true" />
                  ) : (
                    <EyeOff className="h-4 w-4" aria-hidden="true" />
                  )}
                </button>
              )}
            </div>
          </div>

          <div className="mt-1 flex flex-wrap items-center gap-x-1.5 gap-y-0.5 text-xs text-slate-400">
            <span className="truncate">{channel.group}</span>
            <span aria-hidden="true">·</span>
            <span className="uppercase font-mono text-[11px]">{channel.format}</span>
            {channel.resolutionHint && (
              <>
                <span aria-hidden="true">·</span>
                <span className="tabular-nums">{channel.resolutionHint}</span>
              </>
            )}
            {channel.isDirectIp && (
              <>
                <span aria-hidden="true">·</span>
                <span className="text-[#00D4FF]">IP:Puerto</span>
              </>
            )}
            {isDuplicate && (
              <>
                <span aria-hidden="true">·</span>
                <span className="text-amber-400">Duplicado</span>
              </>
            )}
          </div>

          {currentProgram && (
            <p className="mt-1.5 tabular-nums text-[11px] text-slate-500">
              {formatTimeClock(currentProgram.start)}–{formatTimeClock(currentProgram.stop)} · {currentProgram.category}
            </p>
          )}
        </div>
      </div>
    </article>
  );
}
