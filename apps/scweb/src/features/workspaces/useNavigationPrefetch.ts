import { useEffect } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { workspaceRouteQueryOptions } from "./prepareWorkspace";
import { useProfile } from "../../shared/session";

export function useNavigationPrefetch() {
  const client = useQueryClient();
  const profile = useProfile();
  useEffect(() => {
    let timer: ReturnType<typeof setTimeout> | undefined;
    let candidate: HTMLAnchorElement | null = null;

    function clear() {
      clearTimeout(timer);
      candidate = null;
    }

    function enter(event: Event) {
      const link =
        event.target instanceof Element
          ? event.target.closest("a[href]")
          : null;
      if (
        !(link instanceof HTMLAnchorElement) ||
        link === candidate ||
        link.target ||
        link.hasAttribute("download")
      )
        return;
      const url = new URL(link.href);
      if (
        url.origin !== window.location.origin ||
        url.pathname !== window.location.pathname ||
        !/^#\/(workspaces\/|spaces$|inbox$)/.test(url.hash)
      )
        return;
      if (url.hash === window.location.hash) return;
      clear();
      candidate = link;
      timer = setTimeout(() => {
        const target = new URL(url.hash.slice(1), window.location.origin);
        void client.prefetchQuery(
          workspaceRouteQueryOptions(
            client,
            target.pathname,
            target.search,
            profile.id,
          ),
        );
      }, 100);
    }

    function leave(event: MouseEvent | FocusEvent) {
      if (
        candidate &&
        event.relatedTarget instanceof Node &&
        candidate.contains(event.relatedTarget)
      )
        return;
      clear();
    }

    document.addEventListener("pointerover", enter);
    document.addEventListener("focusin", enter);
    document.addEventListener("pointerout", leave);
    document.addEventListener("focusout", leave);
    return () => {
      clear();
      document.removeEventListener("pointerover", enter);
      document.removeEventListener("focusin", enter);
      document.removeEventListener("pointerout", leave);
      document.removeEventListener("focusout", leave);
    };
  }, [client, profile.id]);
}
