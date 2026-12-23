import { Suspense, useDeferredValue } from "react";
import type { ReactNode } from "react";
import { useQueryClient, useSuspenseQuery } from "@tanstack/react-query";
import { useLocation } from "react-router-dom";
import type { Location } from "react-router-dom";
import { StartupScreen } from "../../shared/StartupScreen";
import { useProfile } from "../../shared/session";
import { workspaceRouteQueryOptions } from "./prepareWorkspace";
import { useNavigationPrefetch } from "./useNavigationPrefetch";
import { WorkspaceTransitionContext } from "./navigation";
import "./transitions.css";

export function WorkspaceStartup({
  children,
}: {
  children: (location: Location) => ReactNode;
}) {
  const location = useLocation();
  const preparedLocation = useDeferredValue(location);
  const pending = location !== preparedLocation;
  useNavigationPrefetch();

  return (
    <WorkspaceTransitionContext
      value={{
        pending,
        changingPage:
          pending && location.pathname !== preparedLocation.pathname,
      }}
    >
      {pending && (
        <div
          className="navigation-progress"
          role="status"
          aria-label="正在切换页面"
        >
          <span />
        </div>
      )}
      <Suspense fallback={<StartupScreen />}>
        <PreparedRoute location={preparedLocation}>{children}</PreparedRoute>
      </Suspense>
    </WorkspaceTransitionContext>
  );
}

function PreparedRoute({
  location,
  children,
}: {
  location: Location;
  children: (location: Location) => ReactNode;
}) {
  const client = useQueryClient();
  const profile = useProfile();
  useSuspenseQuery(
    workspaceRouteQueryOptions(
      client,
      location.pathname,
      location.search,
      profile.id,
    ),
  );
  return children(location);
}
