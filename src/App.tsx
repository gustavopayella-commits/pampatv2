import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  CalendarClock,
  Clock,
  Cpu,
  Download,
  Film,
  FolderKanban,
  Grid3x3,
  Heart,
  Home,
  ListPlus,
  Lock,
  Play,
  Radio,
  Search,
  Settings,
  Tv2,
} from 'lucide-react';
import { ChannelCard } from './components/ChannelCard';
import { VideoPlayerModal } from './components/VideoPlayerModal';
import { PlaylistManager } from './components/PlaylistManager';
import { PlaylistLockGate } from './components/PlaylistLockGate';
import { EpgGuide } from './components/EpgGuide';
import { CompatibilityView } from './components/CompatibilityView';
import { AndroidProjectView } from './components/AndroidProjectView';
import { SettingsView } from './components/SettingsView';
import {
  DEFAULT_SETTINGS,
  EMPTY_CHANNELS,
  EMPTY_EPG,
  EMPTY_PLAYLISTS,
  PAMPATV_ASSETS,
} from './data/seedData';
import type {
  AppSettings,
  Channel,
  EpgProgram,
  HistoryEntry,
  PlaylistSource,
  SortMode,
  ViewId,
} from './types/iptv';
import { findDuplicateChannels, matchEpgToChannel } from './utils/parsers';

const STORAGE_KEYS = {
  playlists: 'pampatv_playlists_v2',
  channels: 'pampatv_channels_v2',
  favorites: 'pampatv_favorites_v2',
  history: 'pampatv_history_v2',
  settings: 'pampatv_settings_v2',
  epg: 'pampatv_epg_v2',
};

const OLD_V1_KEYS = [
  'pampatv_playlists_v1',
  'pampatv_channels_v1',
  'pampatv_favorites_v1',
  'pampatv_history_v1',
  'pampatv_settings_v1',
  'pampatv_epg_v1',
];

function readStorage<T>(key: string, fallback: T): T {
  try {
    const raw = localStorage.getItem(key);
    return raw ? (JSON.parse(raw) as T) : fallback;
  } catch {
    return fallback;
  }
}

const NAV_ITEMS: { id: ViewId; label: string; icon: React.ComponentType<{ className?: string }> }[] = [
  { id: 'home', label: 'Inicio', icon: Home },
  { id: 'live', label: 'TV en vivo', icon: Radio },
  { id: 'movies', label: 'Películas', icon: Film },
  { id: 'series', label: 'Series', icon: Tv2 },
  { id: 'favorites', label: 'Favoritos', icon: Heart },
  { id: 'history', label: 'Historial', icon: Clock },
  { id: 'categories', label: 'Categorías', icon: Grid3x3 },
  { id: 'epg', label: 'Guía EPG', icon: CalendarClock },
  { id: 'playlists', label: 'Listas IPTV', icon: ListPlus },
  { id: 'compatibility', label: 'Compatibilidad', icon: Cpu },
  { id: 'android', label: 'PaMpATv ZIP', icon: FolderKanban },
  { id: 'settings', label: 'Configuración', icon: Settings },
];

export default function App() {
  const [view, setView] = useState<ViewId>('home');
  const [playlists, setPlaylists] = useState<PlaylistSource[]>(() =>
    readStorage(STORAGE_KEYS.playlists, EMPTY_PLAYLISTS)
  );
  const [channels, setChannels] = useState<Channel[]>(() =>
    readStorage(STORAGE_KEYS.channels, EMPTY_CHANNELS)
  );
  const [favorites, setFavorites] = useState<string[]>(() =>
    readStorage(STORAGE_KEYS.favorites, [])
  );
  const [history, setHistory] = useState<HistoryEntry[]>(() =>
    readStorage(STORAGE_KEYS.history, [])
  );
  const [epgPrograms, setEpgPrograms] = useState<EpgProgram[]>(() =>
    readStorage(STORAGE_KEYS.epg, EMPTY_EPG)
  );
  const [settings, setSettings] = useState<AppSettings>(() =>
    readStorage(STORAGE_KEYS.settings, DEFAULT_SETTINGS)
  );

  // In-memory Bearer token ONLY (never stored in localStorage/sessionStorage)
  const [panelToken, setPanelToken] = useState<string | null>(null);

  const [activeChannel, setActiveChannel] = useState<Channel | null>(null);
  const [searchQuery, setSearchQuery] = useState('');
  const [selectedCategory, setSelectedCategory] = useState<string>('Todas');
  const [sortMode, setSortMode] = useState<SortMode>('order');
  const [showHidden, setShowHidden] = useState(false);

  // Clean legacy demo keys once on mount
  useEffect(() => {
    try {
      for (const k of OLD_V1_KEYS) localStorage.removeItem(k);
    } catch {
      // ignore
    }
  }, []);

  // Persist user data to localStorage
  useEffect(() => {
    try { localStorage.setItem(STORAGE_KEYS.playlists, JSON.stringify(playlists)); } catch { /* ignore */ }
  }, [playlists]);
  useEffect(() => {
    try { localStorage.setItem(STORAGE_KEYS.channels, JSON.stringify(channels)); } catch { /* ignore */ }
  }, [channels]);
  useEffect(() => {
    try { localStorage.setItem(STORAGE_KEYS.favorites, JSON.stringify(favorites)); } catch { /* ignore */ }
  }, [favorites]);
  useEffect(() => {
    try { localStorage.setItem(STORAGE_KEYS.history, JSON.stringify(history)); } catch { /* ignore */ }
  }, [history]);
  useEffect(() => {
    try { localStorage.setItem(STORAGE_KEYS.epg, JSON.stringify(epgPrograms)); } catch { /* ignore */ }
  }, [epgPrograms]);
  useEffect(() => {
    try { localStorage.setItem(STORAGE_KEYS.settings, JSON.stringify(settings)); } catch { /* ignore */ }
  }, [settings]);

  // Toggle Low-RAM TV Box compatibility class on body
  useEffect(() => {
    document.body.classList.toggle('low-ram-mode', settings.lowRamMode);
  }, [settings.lowRamMode]);

  const enabledPlaylistIds = useMemo(
    () => new Set(playlists.filter((p) => p.enabled).map((p) => p.id)),
    [playlists]
  );

  const activeChannels = useMemo(
    () => channels.filter((c) => enabledPlaylistIds.has(c.playlistId)),
    [channels, enabledPlaylistIds]
  );

  const { duplicateIds } = useMemo(() => findDuplicateChannels(activeChannels), [activeChannels]);

  const categories = useMemo(() => {
    const map = new Map<string, number>();
    for (const c of activeChannels) {
      if (c.hidden && !showHidden) continue;
      map.set(c.group, (map.get(c.group) ?? 0) + 1);
    }
    return Array.from(map.entries()).sort((a, b) => b[1] - a[1]);
  }, [activeChannels, showHidden]);

  const filterAndSort = useCallback(
    (list: Channel[]) => {
      const q = searchQuery.trim().toLowerCase();
      const filtered = list.filter((c) => {
        if (!showHidden && c.hidden) return false;
        if (selectedCategory !== 'Todas' && c.group !== selectedCategory) return false;
        if (!q) return true;
        return (
          c.name.toLowerCase().includes(q) ||
          c.group.toLowerCase().includes(q) ||
          c.format.toLowerCase().includes(q) ||
          (c.country?.toLowerCase().includes(q) ?? false)
        );
      });
      const copy = [...filtered];
      if (sortMode === 'name-asc') copy.sort((a, b) => a.name.localeCompare(b.name));
      else if (sortMode === 'name-desc') copy.sort((a, b) => b.name.localeCompare(a.name));
      else if (sortMode === 'category') copy.sort((a, b) => a.group.localeCompare(b.group) || a.name.localeCompare(b.name));
      else copy.sort((a, b) => a.number - b.number);
      return copy;
    },
    [searchQuery, selectedCategory, showHidden, sortMode]
  );

  const liveList = useMemo(
    () => filterAndSort(activeChannels.filter((c) => c.kind === 'live')),
    [activeChannels, filterAndSort]
  );
  const movieList = useMemo(
    () => filterAndSort(activeChannels.filter((c) => c.kind === 'movie')),
    [activeChannels, filterAndSort]
  );
  const seriesList = useMemo(
    () => filterAndSort(activeChannels.filter((c) => c.kind === 'series')),
    [activeChannels, filterAndSort]
  );
  const favoriteList = useMemo(
    () => filterAndSort(activeChannels.filter((c) => favorites.includes(c.id))),
    [activeChannels, favorites, filterAndSort]
  );

  const toggleFavorite = useCallback((channelId: string) => {
    setFavorites((prev) =>
      prev.includes(channelId) ? prev.filter((id) => id !== channelId) : [...prev, channelId]
    );
  }, []);

  const toggleHide = useCallback((channelId: string) => {
    setChannels((prev) =>
      prev.map((c) => (c.id === channelId ? { ...c, hidden: !c.hidden } : c))
    );
  }, []);

  const recordHistory = useCallback((channel: Channel, durationSec: number) => {
    setHistory((prev) => {
      const rest = prev.filter((h) => h.channelId !== channel.id);
      return [
        {
          channelId: channel.id,
          channelName: channel.name,
          group: channel.group,
          watchedAt: Date.now(),
          durationSec,
          kind: channel.kind,
        },
        ...rest,
      ].slice(0, 40);
    });
  }, []);

  const handleAddPlaylist = useCallback(
    (source: PlaylistSource, newChannels: Channel[], newEpg?: EpgProgram[]) => {
      setPlaylists((prev) => [source, ...prev]);
      if (newChannels.length) setChannels((prev) => [...prev, ...newChannels]);
      if (newEpg?.length) setEpgPrograms((prev) => [...newEpg, ...prev]);
    },
    []
  );

  const handleTogglePlaylist = useCallback((playlistId: string) => {
    setPlaylists((prev) =>
      prev.map((p) => (p.id === playlistId ? { ...p, enabled: !p.enabled } : p))
    );
  }, []);

  const handleDeletePlaylist = useCallback((playlistId: string) => {
    setPlaylists((prev) => prev.filter((p) => p.id !== playlistId));
    setChannels((prev) => prev.filter((c) => c.playlistId !== playlistId));
  }, []);

  const handleRemoveDuplicates = useCallback(() => {
    const { duplicateIds: dups } = findDuplicateChannels(channels);
    if (!dups.size) return;
    setChannels((prev) => prev.filter((c) => !dups.has(c.id)));
  }, [channels]);

  const handleUpdateSettings = useCallback((patch: Partial<AppSettings>) => {
    setSettings((prev) => ({
      ...prev,
      ...patch,
      buffer: patch.buffer ? { ...prev.buffer, ...patch.buffer } : prev.buffer,
    }));
  }, []);

  const handleResetAll = useCallback(() => {
    setPlaylists(EMPTY_PLAYLISTS);
    setChannels(EMPTY_CHANNELS);
    setFavorites([]);
    setHistory([]);
    setEpgPrograms(EMPTY_EPG);
    setSettings(DEFAULT_SETTINGS);
    setSelectedCategory('Todas');
    setSearchQuery('');
  }, []);

  const renderChannelToolbar = (totalCount: number) => (
    <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-white/[0.07] bg-[#0B1018] p-3">
      <div className="flex flex-1 flex-wrap items-center gap-2 min-w-[240px]">
        <div className="relative flex-1 min-w-[180px] max-w-sm">
          <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-500" />
          <label htmlFor="global-channel-search" className="sr-only">
            Buscar canales
          </label>
          <input
            id="global-channel-search"
            type="text"
            placeholder="Buscar canal, categoría o formato…"
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            className="w-full rounded-lg border border-white/10 bg-[#070B12] py-2 pl-9 pr-3 text-sm text-white placeholder:text-slate-500 focus:border-[#00FF87] focus:outline-none"
          />
        </div>

        <select
          aria-label="Filtrar por categoría"
          value={selectedCategory}
          onChange={(e) => setSelectedCategory(e.target.value)}
          className="rounded-lg border border-white/10 bg-[#070B12] px-3 py-2 text-xs text-slate-200"
        >
          <option value="Todas">Todas las categorías</option>
          {categories.map(([cat, count]) => (
            <option key={cat} value={cat}>
              {cat} ({count})
            </option>
          ))}
        </select>

        <select
          aria-label="Ordenar canales"
          value={sortMode}
          onChange={(e) => setSortMode(e.target.value as SortMode)}
          className="rounded-lg border border-white/10 bg-[#070B12] px-3 py-2 text-xs text-slate-200"
        >
          <option value="order">Orden original</option>
          <option value="name-asc">Nombre A–Z</option>
          <option value="name-desc">Nombre Z–A</option>
          <option value="category">Por categoría</option>
        </select>
      </div>

      <div className="flex items-center gap-3 text-xs text-slate-400">
        <label className="flex cursor-pointer items-center gap-1.5 whitespace-nowrap">
          <input
            type="checkbox"
            checked={showHidden}
            onChange={(e) => setShowHidden(e.target.checked)}
            className="accent-[#00D4FF]"
          />
          Ver ocultos
        </label>
        <span className="tabular-nums font-mono">{totalCount} ítems</span>
      </div>
    </div>
  );

  const renderChannelGrid = (list: Channel[], emptyMsg: string) => {
    if (!list.length) {
      return (
        <div className="rounded-xl border border-white/[0.08] bg-[#0D131E] p-10 text-center">
          <p className="font-display text-lg font-semibold text-white">{emptyMsg}</p>
          <p className="mt-1 text-sm text-slate-400">
            No hay listas precargadas. Desbloquea el panel protegido Listas IPTV para cargar tu lista M3U, Xtream Codes o IP:Puerto.
          </p>
          <button
            type="button"
            onClick={() => {
              setSelectedCategory('Todas');
              setSearchQuery('');
              setView('playlists');
            }}
            className="mt-5 inline-flex items-center gap-2 rounded-lg bg-[#00FF87] px-4 py-2 text-sm font-semibold text-[#05070B]"
          >
            <Lock className="h-4 w-4" />
            Abrir Listas IPTV
          </button>
        </div>
      );
    }
    const now = Date.now();
    return (
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4">
        {list.map((ch) => (
          <ChannelCard
            key={ch.id}
            channel={ch}
            isFavorite={favorites.includes(ch.id)}
            isDuplicate={duplicateIds.has(ch.id)}
            currentProgram={matchEpgToChannel(ch, epgPrograms, now).current}
            onPlay={setActiveChannel}
            onToggleFavorite={toggleFavorite}
            onToggleHide={toggleHide}
          />
        ))}
      </div>
    );
  };

  const featuredChannel = activeChannels[0] ?? null;
  const mobileTabs = NAV_ITEMS.slice(0, 5);

  return (
    <div className="flex min-h-screen bg-[#05070B] text-slate-100">
      {/* Desktop / Android TV Sidebar */}
      <aside className="hidden w-64 shrink-0 flex-col border-r border-white/[0.07] bg-[#070A10] lg:sticky lg:top-0 lg:flex lg:h-screen">
        <div className="flex items-center gap-3 px-5 py-6">
          <div className="h-11 w-11 shrink-0 overflow-hidden rounded-full border border-[#00D4FF]/50 bg-white p-0.5">
            <img
              src={PAMPATV_ASSETS.logo}
              alt="PaMpATv"
              className="h-full w-full rounded-full object-cover"
            />
          </div>
          <span className="font-display text-xl font-bold tracking-tight text-white">
            PaMpA<span className="text-[#00FF87]">Tv</span>
          </span>
        </div>

        <nav aria-label="Navegación principal" className="flex-1 space-y-0.5 overflow-y-auto px-3 pb-4">
          {NAV_ITEMS.map((item) => {
            const Icon = item.icon;
            const active = view === item.id;
            return (
              <button
                key={item.id}
                type="button"
                data-focusable="true"
                onClick={() => setView(item.id)}
                className={`flex w-full items-center gap-3 rounded-lg px-3.5 py-2.5 text-sm font-medium transition-colors whitespace-nowrap ${
                  active
                    ? 'bg-[#00FF87]/10 text-[#00FF87] border border-[#00FF87]/25'
                    : 'text-slate-400 border border-transparent hover:bg-white/[0.04] hover:text-white'
                }`}
              >
                <Icon className="h-4 w-4 shrink-0" aria-hidden="true" />
                <span className="flex-1 text-left">{item.label}</span>
                {item.id === 'playlists' && (
                  <Lock className={`h-3.5 w-3.5 ${panelToken ? 'text-[#00FF87]' : 'text-slate-500'}`} aria-hidden="true" />
                )}
              </button>
            );
          })}
        </nav>

        <div className="border-t border-white/[0.07] p-4">
          <a
            href="/api/download/pampatv-zip?includeWeb=1"
            download="PaMpATv.zip"
            className="flex w-full items-center justify-center gap-2 rounded-lg bg-[#00FF87] px-4 py-2.5 text-xs font-semibold text-[#05070B] transition-opacity hover:opacity-90"
          >
            <Download className="h-3.5 w-3.5" />
            Descargar PaMpATv.zip
          </a>
        </div>
      </aside>

      {/* Main Content Area */}
      <div className="flex min-w-0 flex-1 flex-col">
        {/* Compact Top Bar Contract (3 zones) */}
        <header className="sticky top-0 z-30 flex items-center justify-between gap-6 border-b border-white/[0.07] bg-[#05070B]/90 px-4 py-3 backdrop-blur-md lg:px-8">
          <div className="flex items-center gap-2.5 whitespace-nowrap shrink-0 lg:hidden">
            <div className="h-8 w-8 overflow-hidden rounded-full border border-[#00D4FF]/50 bg-white p-0.5">
              <img src={PAMPATV_ASSETS.logo} alt="PaMpATv" className="h-full w-full rounded-full object-cover" />
            </div>
            <span className="font-display text-lg font-bold text-white">
              PaMpA<span className="text-[#00FF87]">Tv</span>
            </span>
          </div>

          <div className="hidden items-center gap-6 text-sm text-slate-400 lg:flex">
            {(['live', 'movies', 'series', 'epg'] as ViewId[]).map((id) => {
              const info = NAV_ITEMS.find((n) => n.id === id)!;
              return (
                <button
                  key={id}
                  type="button"
                  onClick={() => setView(id)}
                  className={`whitespace-nowrap shrink-0 pb-0.5 transition-colors ${
                    view === id ? 'border-b border-[#00FF87] text-white' : 'hover:text-white'
                  }`}
                >
                  {info.label}
                </button>
              );
            })}
          </div>

          <div className="flex items-center gap-3 shrink-0">
            <button
              type="button"
              onClick={() => setView('playlists')}
              className="flex items-center gap-1.5 rounded-lg bg-[#00FF87] px-4 py-2 text-xs font-semibold text-[#05070B] transition-opacity hover:opacity-90 whitespace-nowrap shrink-0"
            >
              <Lock className="h-3.5 w-3.5" />
              Listas IPTV
            </button>
          </div>
        </header>

        <main className="mx-auto w-full max-w-[1440px] flex-1 px-4 pb-24 pt-6 lg:px-8 lg:pb-12">
          {view === 'home' && (
            <div className="space-y-10">
              {/* Futuristic TV Hero */}
              <section className="relative overflow-hidden rounded-2xl border border-white/[0.08] bg-[#080C13]">
                <img
                  src={PAMPATV_ASSETS.hero}
                  alt="PaMpATv Home Cinema"
                  className="absolute inset-0 h-full w-full object-cover object-right opacity-85"
                />
                <div className="hero-mask-gradient relative z-10 flex min-h-[300px] flex-col justify-center px-6 py-10 sm:px-10 lg:min-h-[340px]">
                  <p className="font-mono text-xs text-[#00D4FF]">
                    Android TV · TV Box · Tablets · Móviles
                  </p>
                  <h1 className="mt-2 max-w-xl font-display text-4xl font-bold leading-tight text-white sm:text-5xl">
                    PaMpATv Reproductor Universal
                  </h1>
                  <p className="mt-3 max-w-lg text-sm leading-relaxed text-slate-300">
                    Reproductor limpio sin listas precargadas. Desbloquea el panel protegido con contraseña para agregar tus propias fuentes M3U, M3U8, Xtream Codes, XMLTV o IP:Puerto.
                  </p>
                  <div className="mt-6 flex flex-wrap items-center gap-3">
                    {featuredChannel ? (
                      <button
                        type="button"
                        onClick={() => setActiveChannel(featuredChannel)}
                        className="flex items-center gap-2 rounded-lg bg-[#00FF87] px-5 py-2.5 text-sm font-semibold text-[#05070B] transition-opacity hover:opacity-90"
                      >
                        <Play className="h-4 w-4 fill-current" />
                        Ver {featuredChannel.name}
                      </button>
                    ) : (
                      <button
                        type="button"
                        onClick={() => setView('playlists')}
                        className="flex items-center gap-2 rounded-lg bg-[#00FF87] px-5 py-2.5 text-sm font-semibold text-[#05070B] transition-opacity hover:opacity-90"
                      >
                        <Lock className="h-4 w-4" />
                        Agregar primera lista
                      </button>
                    )}
                    <button
                      type="button"
                      onClick={() => setView('android')}
                      className="flex items-center gap-2 rounded-lg border border-white/15 bg-black/40 px-4 py-2.5 text-sm font-medium text-white backdrop-blur-sm hover:bg-white/10"
                    >
                      <Download className="h-4 w-4 text-[#00D4FF]" />
                      Descargar PaMpATv.zip
                    </button>
                  </div>
                </div>
              </section>

              {/* Quick summary strip */}
              <div className="grid grid-cols-2 gap-4 lg:grid-cols-4">
                <button
                  type="button"
                  onClick={() => setView('live')}
                  className="tv-card rounded-xl border border-white/[0.08] bg-[#0D131E] p-4 text-left"
                >
                  <div className="text-xs text-slate-400">TV en vivo</div>
                  <div className="tabular-nums mt-1 font-display text-2xl font-bold text-white">
                    {activeChannels.filter((c) => c.kind === 'live' && !c.hidden).length}
                  </div>
                </button>
                <button
                  type="button"
                  onClick={() => setView('movies')}
                  className="tv-card rounded-xl border border-white/[0.08] bg-[#0D131E] p-4 text-left"
                >
                  <div className="text-xs text-slate-400">Películas VOD</div>
                  <div className="tabular-nums mt-1 font-display text-2xl font-bold text-white">
                    {activeChannels.filter((c) => c.kind === 'movie' && !c.hidden).length}
                  </div>
                </button>
                <button
                  type="button"
                  onClick={() => setView('series')}
                  className="tv-card rounded-xl border border-white/[0.08] bg-[#0D131E] p-4 text-left"
                >
                  <div className="text-xs text-slate-400">Series</div>
                  <div className="tabular-nums mt-1 font-display text-2xl font-bold text-white">
                    {activeChannels.filter((c) => c.kind === 'series' && !c.hidden).length}
                  </div>
                </button>
                <button
                  type="button"
                  onClick={() => setView('playlists')}
                  className="tv-card rounded-xl border border-white/[0.08] bg-[#0D131E] p-4 text-left"
                >
                  <div className="text-xs text-slate-400">Listas cargadas</div>
                  <div className="tabular-nums mt-1 font-display text-2xl font-bold text-[#00FF87]">
                    {playlists.length}
                  </div>
                </button>
              </div>

              {activeChannels.length === 0 ? (
                <section className="rounded-2xl border border-dashed border-white/15 bg-[#0A0F18] p-10 text-center">
                  <div className="mx-auto h-20 w-20 overflow-hidden rounded-full border-2 border-[#00D4FF]/40 bg-white p-1">
                    <img
                      src={PAMPATV_ASSETS.logo}
                      alt="PaMpATv"
                      className="h-full w-full rounded-full object-cover"
                    />
                  </div>
                  <h2 className="mt-4 font-display text-2xl font-bold text-white">
                    Sin listas configuradas
                  </h2>
                  <p className="mx-auto mt-2 max-w-md text-sm text-slate-400">
                    La aplicación inicia completamente limpia sin canales libres precargados. Entra al panel protegido con contraseña para importar tus listas privadas.
                  </p>
                  <button
                    type="button"
                    onClick={() => setView('playlists')}
                    className="mt-6 inline-flex items-center gap-2 rounded-lg bg-[#00FF87] px-5 py-2.5 text-sm font-semibold text-[#05070B]"
                  >
                    <Lock className="h-4 w-4" />
                    Desbloquear Listas IPTV
                  </button>
                </section>
              ) : (
                <>
                  <section className="space-y-4">
                    <div className="flex items-end justify-between gap-4">
                      <h2 className="font-display text-2xl font-bold text-white">TV en vivo destacada</h2>
                      <button
                        type="button"
                        onClick={() => setView('live')}
                        className="text-xs font-medium text-[#00D4FF] hover:underline"
                      >
                        Ver todos
                      </button>
                    </div>
                    <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
                      {activeChannels
                        .filter((c) => c.kind === 'live' && !c.hidden)
                        .slice(0, 4)
                        .map((ch) => (
                          <ChannelCard
                            key={ch.id}
                            channel={ch}
                            isFavorite={favorites.includes(ch.id)}
                            currentProgram={matchEpgToChannel(ch, epgPrograms, Date.now()).current}
                            onPlay={setActiveChannel}
                            onToggleFavorite={toggleFavorite}
                          />
                        ))}
                    </div>
                  </section>

                  {activeChannels.some((c) => c.kind !== 'live' && !c.hidden) && (
                    <section className="space-y-4">
                      <div className="flex items-end justify-between gap-4">
                        <h2 className="font-display text-2xl font-bold text-white">Películas y series</h2>
                        <button
                          type="button"
                          onClick={() => setView('movies')}
                          className="text-xs font-medium text-[#00D4FF] hover:underline"
                        >
                          Explorar catálogo
                        </button>
                      </div>
                      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
                        {activeChannels
                          .filter((c) => c.kind !== 'live' && !c.hidden)
                          .slice(0, 4)
                          .map((ch) => (
                            <ChannelCard
                              key={ch.id}
                              channel={ch}
                              isFavorite={favorites.includes(ch.id)}
                              onPlay={setActiveChannel}
                              onToggleFavorite={toggleFavorite}
                            />
                          ))}
                      </div>
                    </section>
                  )}
                </>
              )}
            </div>
          )}

          {view === 'live' && (
            <div className="space-y-6">
              <div>
                <h1 className="font-display text-3xl font-bold text-white">TV en vivo</h1>
                <p className="mt-1 text-sm text-slate-400">Canales en directo con cambio rápido, EPG asociada y control remoto DPAD.</p>
              </div>
              {renderChannelToolbar(liveList.length)}
              {renderChannelGrid(liveList, 'No hay canales en vivo cargados.')}
            </div>
          )}

          {view === 'movies' && (
            <div className="space-y-6">
              <div>
                <h1 className="font-display text-3xl font-bold text-white">Películas</h1>
                <p className="mt-1 text-sm text-slate-400">Catálogo VOD bajo demanda importado desde listas M3U o Xtream Codes.</p>
              </div>
              {renderChannelToolbar(movieList.length)}
              {renderChannelGrid(movieList, 'No hay películas cargadas.')}
            </div>
          )}

          {view === 'series' && (
            <div className="space-y-6">
              <div>
                <h1 className="font-display text-3xl font-bold text-white">Series</h1>
                <p className="mt-1 text-sm text-slate-400">Temporadas y episodios organizados automáticamente.</p>
              </div>
              {renderChannelToolbar(seriesList.length)}
              {renderChannelGrid(seriesList, 'No hay series cargadas.')}
            </div>
          )}

          {view === 'favorites' && (
            <div className="space-y-6">
              <div>
                <h1 className="font-display text-3xl font-bold text-white">Favoritos</h1>
                <p className="mt-1 text-sm text-slate-400">Acceso rápido a tus canales, películas y series guardadas.</p>
              </div>
              {renderChannelGrid(favoriteList, 'Todavía no agregaste canales a favoritos.')}
            </div>
          )}

          {view === 'history' && (
            <div className="space-y-6">
              <div className="flex items-end justify-between gap-4">
                <div>
                  <h1 className="font-display text-3xl font-bold text-white">Historial de reproducción</h1>
                  <p className="mt-1 text-sm text-slate-400">Canales reproducidos recientemente en este dispositivo.</p>
                </div>
                {history.length > 0 && (
                  <button
                    type="button"
                    onClick={() => setHistory([])}
                    className="rounded-lg border border-white/15 px-3.5 py-2 text-xs text-slate-300 hover:bg-white/5"
                  >
                    Limpiar historial
                  </button>
                )}
              </div>
              {history.length === 0 ? (
                <div className="rounded-xl border border-white/[0.08] bg-[#0D131E] p-10 text-center text-sm text-slate-400">
                  Aún no hay reproducciones registradas.
                </div>
              ) : (
                <div className="divide-y divide-white/[0.06] rounded-xl border border-white/[0.08] bg-[#0D131E]">
                  {history.map((h) => {
                    const ch = channels.find((c) => c.id === h.channelId);
                    return (
                      <div key={h.channelId} className="flex items-center justify-between gap-4 px-5 py-3.5">
                        <div>
                          <div className="font-semibold text-white">{h.channelName}</div>
                          <div className="tabular-nums text-xs text-slate-400">
                            {h.group} · {new Date(h.watchedAt).toLocaleString('es-AR')} · {h.durationSec} s
                          </div>
                        </div>
                        {ch && (
                          <button
                            type="button"
                            onClick={() => setActiveChannel(ch)}
                            className="rounded-lg bg-[#00FF87]/12 px-3 py-1.5 text-xs font-semibold text-[#00FF87] hover:bg-[#00FF87]/20"
                          >
                            Reproducir
                          </button>
                        )}
                      </div>
                    );
                  })}
                </div>
              )}
            </div>
          )}

          {view === 'categories' && (
            <div className="space-y-6">
              <div>
                <h1 className="font-display text-3xl font-bold text-white">Categorías</h1>
                <p className="mt-1 text-sm text-slate-400">Organización automática por países, deportes, noticias, cine, series y más.</p>
              </div>
              {categories.length === 0 ? (
                <div className="rounded-xl border border-white/[0.08] bg-[#0D131E] p-10 text-center text-sm text-slate-400">
                  Las categorías aparecerán automáticamente cuando importes tu primera lista IPTV.
                </div>
              ) : (
                <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
                  {categories.map(([cat, count]) => (
                    <button
                      key={cat}
                      type="button"
                      onClick={() => {
                        setSelectedCategory(cat);
                        setView('live');
                      }}
                      className="tv-card rounded-xl border border-white/[0.08] bg-[#0D131E] p-5 text-left"
                    >
                      <div className="font-display text-lg font-semibold text-white">{cat}</div>
                      <div className="tabular-nums mt-1 text-xs text-[#00D4FF]">{count} canal(es)</div>
                    </button>
                  ))}
                </div>
              )}
            </div>
          )}

          {view === 'epg' && (
            <EpgGuide
              channels={activeChannels}
              programs={epgPrograms}
              onPlayChannel={setActiveChannel}
            />
          )}

          {view === 'playlists' && (
            <PlaylistLockGate token={panelToken} onTokenChange={setPanelToken}>
              {({ lockPanel }) => (
                <PlaylistManager
                  playlists={playlists}
                  channels={channels}
                  authToken={panelToken || ''}
                  onLockPanel={() => void lockPanel()}
                  onAddPlaylist={handleAddPlaylist}
                  onTogglePlaylist={handleTogglePlaylist}
                  onDeletePlaylist={handleDeletePlaylist}
                  onRemoveDuplicates={handleRemoveDuplicates}
                />
              )}
            </PlaylistLockGate>
          )}

          {view === 'compatibility' && (
            <CompatibilityView settings={settings} onUpdateSettings={handleUpdateSettings} />
          )}

          {view === 'android' && <AndroidProjectView />}

          {view === 'settings' && (
            <SettingsView
              settings={settings}
              onUpdateSettings={handleUpdateSettings}
              onResetAll={handleResetAll}
            />
          )}
        </main>
      </div>

      {/* Mobile bottom thumb bar */}
      <nav
        aria-label="Navegación móvil"
        className="fixed bottom-0 left-0 right-0 z-40 grid grid-cols-5 border-t border-white/[0.08] bg-[#070A10]/95 backdrop-blur-md lg:hidden"
      >
        {mobileTabs.map((item) => {
          const Icon = item.icon;
          const active = view === item.id;
          return (
            <button
              key={item.id}
              type="button"
              onClick={() => setView(item.id)}
              className={`flex min-h-[56px] flex-col items-center justify-center gap-0.5 text-[10px] font-medium ${
                active ? 'text-[#00FF87]' : 'text-slate-400'
              }`}
            >
              <Icon className="h-5 w-5" aria-hidden="true" />
              <span className="truncate max-w-[68px]">{item.label}</span>
            </button>
          );
        })}
      </nav>

      {/* Full Universal Player Modal */}
      {activeChannel && (
        <VideoPlayerModal
          channel={activeChannel}
          channels={activeChannels}
          epgPrograms={epgPrograms}
          settings={settings}
          isFavorite={favorites.includes(activeChannel.id)}
          onClose={() => setActiveChannel(null)}
          onSelectChannel={setActiveChannel}
          onToggleFavorite={toggleFavorite}
          onUpdateSettings={handleUpdateSettings}
          onRecordHistory={recordHistory}
        />
      )}
    </div>
  );
}
