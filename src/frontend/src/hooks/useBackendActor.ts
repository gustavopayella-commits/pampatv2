import { createActor } from "@/backend";
import { createActorWithConfig } from "@caffeineai/core-infrastructure";
import { useQuery } from "@tanstack/react-query";

/**
 * pampaTv es de acceso abierto: no hay cuentas ni inicio de sesión, así que el
 * actor se crea siempre de forma anónima. No se usa `useActor` del paquete de
 * infraestructura porque ese hook depende del contexto de Internet Identity.
 */
export function useBackendActor() {
  const actorQuery = useQuery({
    queryKey: ["actor", "anonymous"],
    queryFn: async () => createActorWithConfig(createActor),
    staleTime: Number.POSITIVE_INFINITY,
    retry: 1,
  });

  return {
    actor: actorQuery.data ?? null,
    isFetching: actorQuery.isFetching,
  };
}
