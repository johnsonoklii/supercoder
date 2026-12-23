import { createContext, useContext } from "react";
import { QueryClient } from "@tanstack/react-query";
import type { Profile } from "./types";
import { ApiError } from "./api";

export const ProfileContext = createContext<Profile | null>(null);

export function useProfile(): Profile {
  const profile = useContext(ProfileContext);
  if (!profile) throw new Error("请先登录");
  return profile;
}

export function createQueryClient(): QueryClient {
  return new QueryClient({
    defaultOptions: {
      queries: {
        staleTime: 15_000,
        retryOnMount: false,
        retry: (count, error) =>
          !(error instanceof ApiError && error.status < 500) && count < 1,
      },
    },
  });
}
