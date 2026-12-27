/**
 * Where usage events go. There is no built-in endpoint: the operator names both the host and
 * the key, and turns telemetry on with `T3CODE_TELEMETRY_ENABLED=true`. Anything less sends nothing.
 */
export interface IngestTarget {
  readonly host: string;
  readonly key: string;
}

export interface IngestSettings {
  readonly enabled: boolean | undefined;
  readonly host: string | undefined;
  readonly key: string | undefined;
}

export function resolveIngestTarget(settings: IngestSettings): IngestTarget | null {
  if (settings.enabled !== true) return null;
  const key = settings.key?.trim() ?? "";
  const host = settings.host?.trim() ?? "";
  if (key === "" || host === "") return null;
  let url: URL;
  try {
    url = new URL(host);
  } catch {
    return null;
  }
  if (url.protocol !== "https:" && url.protocol !== "http:") return null;
  return { host: host.replace(/\/+$/, ""), key };
}
