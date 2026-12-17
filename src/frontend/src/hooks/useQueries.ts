import type {
  CategoryId,
  ChannelId,
  ListId,
  ListResult,
  ParsedChannel,
  PinResult,
  PlaylistConfig,
} from "@/backend";
import { useBackendActor } from "@/hooks/useBackendActor";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";

const CATALOG_STALE = 5 * 60 * 1000;
const EPG_STALE = 60 * 1000;

export function useCatalogSummary() {
  const { actor, isFetching } = useBackendActor();
  return useQuery({
    queryKey: ["catalog", "summary"],
    queryFn: async () => {
      if (!actor) return null;
      return actor.getCatalogSummary();
    },
    enabled: !!actor && !isFetching,
    staleTime: CATALOG_STALE,
  });
}

export function useCategories(listId?: ListId) {
  const { actor, isFetching } = useBackendActor();
  return useQuery({
    queryKey: ["catalog", "categories", listId?.toString() ?? "all"],
    queryFn: async () => {
      if (!actor) return [];
      return actor.listCategories(listId ?? null);
    },
    enabled: !!actor && !isFetching,
    staleTime: CATALOG_STALE,
  });
}

export function useChannels(categoryId?: CategoryId, listId?: ListId) {
  const { actor, isFetching } = useBackendActor();
  return useQuery({
    queryKey: [
      "catalog",
      "channels",
      categoryId?.toString() ?? "all",
      listId?.toString() ?? "all",
    ],
    queryFn: async () => {
      if (!actor) return [];
      return actor.listChannels(categoryId ?? null, listId ?? null);
    },
    enabled: !!actor && !isFetching,
    staleTime: CATALOG_STALE,
  });
}

export function useChannel(channelId: ChannelId | undefined) {
  const { actor, isFetching } = useBackendActor();
  return useQuery({
    queryKey: ["catalog", "channel", channelId?.toString() ?? "none"],
    queryFn: async () => {
      if (!actor || channelId === undefined) return null;
      return actor.getChannel(channelId);
    },
    enabled: !!actor && !isFetching && channelId !== undefined,
    staleTime: CATALOG_STALE,
  });
}

export function usePlaylists() {
  const { actor, isFetching } = useBackendActor();
  return useQuery({
    queryKey: ["catalog", "playlists"],
    queryFn: async () => {
      if (!actor) return [];
      return actor.listPlaylists();
    },
    enabled: !!actor && !isFetching,
    staleTime: CATALOG_STALE,
  });
}

export function useEpgStatus() {
  const { actor, isFetching } = useBackendActor();
  return useQuery({
    queryKey: ["epg", "status"],
    queryFn: async () => {
      if (!actor) return null;
      return actor.getEpgStatus();
    },
    enabled: !!actor && !isFetching,
    staleTime: EPG_STALE,
  });
}

export function useChannelEpg(tvgId: string | undefined) {
  const { actor, isFetching } = useBackendActor();
  return useQuery({
    queryKey: ["epg", "channel", tvgId ?? "none"],
    queryFn: async () => {
      if (!actor || !tvgId) return null;
      return actor.getChannelEpg(tvgId);
    },
    enabled: !!actor && !isFetching && !!tvgId,
    staleTime: EPG_STALE,
  });
}

/** Invalida todo lo que depende del catálogo tras cambiar listas. */
function useInvalidateCatalog() {
  const queryClient = useQueryClient();
  return () => {
    void queryClient.invalidateQueries({ queryKey: ["catalog"] });
    void queryClient.invalidateQueries({ queryKey: ["epg"] });
  };
}

export function useSavePlaylist() {
  const { actor } = useBackendActor();
  const invalidate = useInvalidateCatalog();
  return useMutation({
    mutationFn: async (input: { pin: string; config: PlaylistConfig }) => {
      if (!actor) throw new Error("El backend no está listo");
      return actor.savePlaylist(input.pin, input.config);
    },
    onSuccess: () => {
      invalidate();
    },
  });
}

export function useAddM3uList() {
  const { actor } = useBackendActor();
  const invalidate = useInvalidateCatalog();
  return useMutation({
    mutationFn: async (input: {
      pin: string;
      name: string;
      channels: ParsedChannel[];
      guideUrl?: string;
      defaultUserAgent?: string;
      defaultReferrer?: string;
    }): Promise<ListResult> => {
      if (!actor) throw new Error("El backend no está listo");
      return actor.addM3uList(
        input.pin,
        input.name,
        input.channels,
        input.guideUrl ?? null,
        input.defaultUserAgent ?? null,
        input.defaultReferrer ?? null,
      );
    },
    onSuccess: () => {
      invalidate();
    },
  });
}

export function useAddXtreamList() {
  const { actor } = useBackendActor();
  const invalidate = useInvalidateCatalog();
  return useMutation({
    mutationFn: async (input: {
      pin: string;
      name: string;
      serverUrl: string;
      username: string;
      password: string;
    }): Promise<ListResult> => {
      if (!actor) throw new Error("El backend no está listo");
      return actor.addXtreamList(
        input.pin,
        input.name,
        input.serverUrl,
        input.username,
        input.password,
      );
    },
    onSuccess: () => {
      invalidate();
    },
  });
}

export function useRefreshXtreamList() {
  const { actor } = useBackendActor();
  const invalidate = useInvalidateCatalog();
  return useMutation({
    mutationFn: async (input: {
      pin: string;
      listId: ListId;
    }): Promise<ListResult> => {
      if (!actor) throw new Error("El backend no está listo");
      return actor.refreshXtreamList(input.pin, input.listId);
    },
    onSuccess: () => {
      invalidate();
    },
  });
}

export function useDeleteList() {
  const { actor } = useBackendActor();
  const invalidate = useInvalidateCatalog();
  return useMutation({
    mutationFn: async (input: {
      pin: string;
      listId: ListId;
    }): Promise<PinResult> => {
      if (!actor) throw new Error("El backend no está listo");
      return actor.deleteList(input.pin, input.listId);
    },
    onSuccess: () => {
      invalidate();
    },
  });
}

export function useChangePin() {
  const { actor } = useBackendActor();
  return useMutation({
    mutationFn: async (input: { pin: string; newPin: string }) => {
      if (!actor) throw new Error("El backend no está listo");
      return actor.changePin(input.pin, input.newPin);
    },
  });
}

export function useRefreshGuide() {
  const { actor } = useBackendActor();
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (pin: string) => {
      if (!actor) throw new Error("El backend no está listo");
      return actor.refreshGuide(pin);
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["epg"] });
    },
  });
}
