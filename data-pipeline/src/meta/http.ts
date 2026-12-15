export const USER_AGENT = "PokiHelp-data-pipeline (+https://github.com/cma-uplink/PokiHelp)";

export interface HttpResponse { status: number; headers: { get(name: string): string | null }; text: string }
export type Get = (url: string) => Promise<HttpResponse>;
export type Sleep = (ms: number) => Promise<void>;
export const sleep: Sleep = (ms) => new Promise((r) => setTimeout(r, ms));

/** GET with our User-Agent and a 120 s timeout; network errors and 5xx retry twice, 30 s apart. Other statuses return as is. */
export async function httpGet(url: string, wait: Sleep = sleep, doFetch: typeof fetch = fetch): Promise<HttpResponse> {
  for (let attempt = 0; ; attempt++) {
    try {
      const res = await doFetch(url, { headers: { "User-Agent": USER_AGENT }, signal: AbortSignal.timeout(120_000) });
      if (res.status < 500 || attempt >= 2) return { status: res.status, headers: res.headers, text: await res.text() };
      console.warn(`${url}: HTTP ${res.status}, retrying`);
    } catch (e) {
      if (attempt >= 2) throw e;
      console.warn(`${url}: ${(e as Error).message}, retrying`);
    }
    await wait(30_000);
  }
}

/** The body of a 200 response; anything else throws, so a job fails loudly and writes nothing. */
export async function fetchText(url: string, get: Get = (u) => httpGet(u)): Promise<string> {
  const res = await get(url);
  if (res.status !== 200) throw new Error(`${url}: HTTP ${res.status}`);
  return res.text;
}
