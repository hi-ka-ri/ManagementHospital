export function unwrapApiPayload<T = any>(payload: any): T {
  if (!payload) return payload;
  if (Array.isArray(payload)) return payload as T;
  if (payload?.data !== undefined && payload?.data !== null && !['success', 'message', 'status'].includes(Object.keys(payload).find((k) => k === 'data') || '')) {
    return payload.data as T;
  }
  if (payload?.data !== undefined && payload?.data !== null) return payload.data as T;
  return payload as T;
}

export function extractPageData<T = any>(response: any) {
  const payload = unwrapApiPayload(response?.data ?? response);
  if (Array.isArray(payload)) return { content: payload as T[], totalPages: 1, totalElements: payload.length };
  if (payload?.content) return { content: payload.content as T[], totalPages: payload.totalPages ?? 1, totalElements: payload.totalElements ?? payload.content.length };
  return { content: [] as T[], totalPages: 1, totalElements: 0 };
}
