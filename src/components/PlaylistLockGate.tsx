import { useEffect, useState } from 'react';
import { Eye, EyeOff, Lock, LockOpen } from 'lucide-react';
import { PAMPATV_ASSETS } from '../data/seedData';

interface PlaylistLockGateProps {
  token: string | null;
  onTokenChange: (token: string | null) => void;
  children: (controls: { lockPanel: () => Promise<void> }) => React.ReactNode;
}

export function PlaylistLockGate({
  token,
  onTokenChange,
  children,
}: PlaylistLockGateProps) {
  const [checking, setChecking] = useState(true);
  const [unlocked, setUnlocked] = useState(false);
  const [password, setPassword] = useState('');
  const [showPass, setShowPass] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    let active = true;
    const verify = async () => {
      try {
        const headers: Record<string, string> = {};
        if (token) headers.Authorization = `Bearer ${token}`;
        const resp = await fetch('/api/panel-auth/status', { headers });
        const data = (await resp.json()) as { unlocked: boolean };
        if (!active) return;
        setUnlocked(Boolean(data.unlocked && token));
        if (!data.unlocked && token) onTokenChange(null);
      } catch {
        if (active) setError('No se pudo verificar el estado de seguridad del panel.');
      } finally {
        if (active) setChecking(false);
      }
    };
    void verify();
    return () => {
      active = false;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const handleUnlock = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    if (!password) {
      setError('Ingresa la contraseña.');
      return;
    }
    setBusy(true);
    try {
      const resp = await fetch('/api/panel-auth/unlock', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ password }),
      });
      const data = await resp.json();
      if (!resp.ok) throw new Error(data.error || 'Contraseña incorrecta.');
      onTokenChange(data.token);
      setUnlocked(true);
      setPassword('');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'No se pudo desbloquear el panel.');
    } finally {
      setBusy(false);
    }
  };

  const lockPanel = async () => {
    try {
      await fetch('/api/panel-auth/lock', {
        method: 'POST',
        headers: token ? { Authorization: `Bearer ${token}` } : {},
      });
    } catch {
      // ignore
    }
    onTokenChange(null);
    setUnlocked(false);
  };

  if (checking) {
    return (
      <div className="rounded-xl border border-white/[0.08] bg-[#0D131E] p-10 text-center text-sm text-slate-400">
        Verificando seguridad del panel…
      </div>
    );
  }

  if (!unlocked || !token) {
    return (
      <div className="mx-auto max-w-md py-8">
        <div className="rounded-2xl border border-white/[0.09] bg-[#0D131E] p-7">
          <div className="flex flex-col items-center text-center">
            <div className="flex h-20 w-20 items-center justify-center overflow-hidden rounded-full border-2 border-[#00D4FF]/50 bg-white p-1">
              <img
                src={PAMPATV_ASSETS.logo}
                alt="PaMpATv"
                className="h-full w-full rounded-full object-cover"
              />
            </div>
            <div className="mt-4 flex items-center gap-2 text-[#00FF87]">
              <Lock className="h-5 w-5" />
              <span className="font-mono text-xs">Acceso protegido</span>
            </div>
            <h1 className="mt-2 font-display text-2xl font-bold text-white">
              Panel de listas bloqueado
            </h1>
            <p className="mt-1.5 text-sm text-slate-400">
              Ingresa la contraseña fija para administrar listas M3U, M3U8, Xtream Codes, XMLTV e IP:Puerto.
            </p>
          </div>

          <form onSubmit={handleUnlock} className="mt-6 space-y-4">
            <div>
              <label htmlFor="panel-password" className="block text-xs font-medium text-slate-300">
                Contraseña
              </label>
              <div className="relative mt-1.5">
                <input
                  id="panel-password"
                  type={showPass ? 'text' : 'password'}
                  required
                  autoComplete="current-password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  placeholder="••••••••"
                  className="w-full rounded-lg border border-white/12 bg-[#070B12] py-2.5 pl-3.5 pr-10 text-sm text-white placeholder:text-slate-500 focus:border-[#00FF87] focus:outline-none"
                />
                <button
                  type="button"
                  aria-label={showPass ? 'Ocultar contraseña' : 'Mostrar contraseña'}
                  onClick={() => setShowPass((v) => !v)}
                  className="absolute right-2.5 top-1/2 -translate-y-1/2 text-slate-400 hover:text-white"
                >
                  {showPass ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                </button>
              </div>
            </div>

            {error && (
              <div
                role="alert"
                className="rounded-lg border border-rose-500/35 bg-rose-500/10 px-3 py-2 text-xs text-rose-300"
              >
                {error}
              </div>
            )}

            <button
              type="submit"
              disabled={busy}
              className="flex w-full items-center justify-center gap-2 rounded-lg bg-[#00FF87] px-4 py-2.5 text-sm font-semibold text-[#05070B] transition-opacity hover:opacity-90 disabled:opacity-60"
            >
              <LockOpen className="h-4 w-4" />
              {busy ? 'Verificando…' : 'Desbloquear panel'}
            </button>
          </form>
        </div>
      </div>
    );
  }

  return <>{children({ lockPanel })}</>;
}
