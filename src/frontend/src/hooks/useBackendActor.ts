import { createActor } from "@/backend";
import { createActorWithConfig } from "@caffeineai/core-infrastructure";
import { useQuery } from "@tanstack/react-query";

/** Crea el actor anónimo y expone claramente cuándo el backend está disponible. */
export function useBackendActor() {
  const actorQuery = useQuery({
    queryKey: ["actor", "anonymous"],
    queryFn: async () => createActorWithConfig(createActor),
    staleTime: Number.POSITIVE_INFINITY,
    retry: 3,
    retryDelay: (attempt) => Math.min(1000 * 2 ** attempt, 5000),
  });

  return {
    actor: actorQuery.data ?? null,
    isFetching: actorQuery.isFetching,
    isReady: !!actorQuery.data && !actorQuery.isFetching,
    error: actorQuery.error,
    retry: actorQuery.refetch,
  };
}
