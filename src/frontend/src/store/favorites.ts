import { create } from "zustand";
import { persist } from "zustand/middleware";

interface FavoritesState {
  ids: string[];
  toggle: (channelId: string) => void;
  isFavorite: (channelId: string) => boolean;
}

/**
 * Favoritos guardados solo en este dispositivo (localStorage).
 * Se indexan por id de canal del catálogo compartido.
 */
export const useFavoritesStore = create<FavoritesState>()(
  persist(
    (set, get) => ({
      ids: [],
      toggle: (channelId) =>
        set((state) => ({
          ids: state.ids.includes(channelId)
            ? state.ids.filter((id) => id !== channelId)
            : [...state.ids, channelId],
        })),
      isFavorite: (channelId) => get().ids.includes(channelId),
    }),
    { name: "pampatv-favorites", version: 1 },
  ),
);

/** Selector reactivo: ¿este canal es favorito? */
export function useIsFavorite(channelId: string | undefined): boolean {
  return useFavoritesStore((state) =>
    channelId ? state.ids.includes(channelId) : false,
  );
}

/** Selector reactivo: lista de ids favoritos. */
export function useFavoriteIds(): string[] {
  return useFavoritesStore((state) => state.ids);
}
