import { useDpadNavigation } from "@/hooks/useDpadNavigation";
import AdminPage from "@/pages/AdminPage";
import EpgPage from "@/pages/EpgPage";
import HomePage from "@/pages/HomePage";
import PlayerPage from "@/pages/PlayerPage";
import {
  Outlet,
  createRootRoute,
  createRoute,
  createRouter,
} from "@tanstack/react-router";

function RootLayout() {
  useDpadNavigation();
  return <Outlet />;
}

const rootRoute = createRootRoute({ component: RootLayout });

const homeRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: "/",
  component: HomePage,
});

const watchRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: "/watch/$channelId",
  component: PlayerPage,
});

const adminRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: "/admin",
  component: AdminPage,
});

const epgRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: "/guia",
  component: EpgPage,
});

const routeTree = rootRoute.addChildren([
  homeRoute,
  watchRoute,
  adminRoute,
  epgRoute,
]);

export const router = createRouter({ routeTree, defaultPreload: "intent" });

declare module "@tanstack/react-router" {
  interface Register {
    router: typeof router;
  }
}
