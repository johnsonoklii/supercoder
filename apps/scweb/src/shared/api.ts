export class ApiError extends Error {
  readonly status: number;
  constructor(status: number, message: string) {
    super(message);
    this.status = status;
  }
}

let csrfToken: string | undefined;
let csrfRequest: Promise<string> | undefined;

export function resetCsrf(): void {
  csrfToken = undefined;
  csrfRequest = undefined;
}

async function csrf(): Promise<string> {
  if (csrfToken) return csrfToken;
  csrfRequest ??= fetch("/api/auth/csrf", { credentials: "same-origin" })
    .then(async (response) => {
      if (!response.ok) throw new Error("无法获取请求令牌，请检查后端服务");
      const result: { token: string } = await response.json();
      csrfToken = result.token;
      return result.token;
    })
    .finally(() => {
      csrfRequest = undefined;
    });
  return csrfRequest;
}

export async function api<T>(
  path: string,
  method = "GET",
  body?: unknown,
  signal?: AbortSignal,
): Promise<T> {
  const headers = new Headers({ Accept: "application/json" });
  if (body !== undefined) headers.set("Content-Type", "application/json");
  if (method !== "GET") headers.set("X-XSRF-TOKEN", await csrf());
  const response = await fetch(`/api${path}`, {
    method,
    headers,
    credentials: "same-origin",
    body: body === undefined ? undefined : JSON.stringify(body),
    signal,
  });
  if (!response.ok) {
    const error: { message?: string } = await response.json().catch(() => ({}));
    if (
      response.status === 401 &&
      path !== "/auth/me" &&
      path !== "/auth/login"
    )
      window.dispatchEvent(new Event("session-expired"));
    if (response.status === 403) resetCsrf();
    throw new ApiError(
      response.status,
      error.message ?? `请求失败 (${response.status})`,
    );
  }
  const text = await response.text();
  return text ? (JSON.parse(text) as T) : (undefined as T);
}
