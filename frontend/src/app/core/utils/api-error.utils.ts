export interface ApiErrorBody {
  businessErrorCode?: number;
  businessErrorDescription?: string;
  error?: string;
  message?: string;
}

/** The error sent by the API. Requests that expect no JSON receive it as text. */
export function getApiErrorBody(error: unknown): ApiErrorBody | null {
  const body = (error as { error?: unknown } | null)?.error;
  if (typeof body !== 'string') {
    return (body as ApiErrorBody) ?? null;
  }
  try {
    return JSON.parse(body) as ApiErrorBody;
  } catch {
    return null;
  }
}

export function getApiErrorMessage(error: unknown, fallback: string): string {
  const body = getApiErrorBody(error);
  return body?.error ?? body?.businessErrorDescription ?? body?.message ?? fallback;
}
