import { localBackend } from "@/backend";
export function useBackendActor() { return { actor: localBackend, isFetching: false }; }
