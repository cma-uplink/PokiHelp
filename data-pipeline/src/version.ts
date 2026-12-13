import { isDeepStrictEqual } from "node:util";
import type { GameDataBody } from "./types.ts";

/** Date-based version YYYYMMDD*10 + n that always exceeds the previous one. */
export function nextDataVersion(old: number | null, today: Date): number {
  const ymd = today.getUTCFullYear() * 10000 + (today.getUTCMonth() + 1) * 100 + today.getUTCDate();
  const base = ymd * 10;
  return old !== null && old >= base ? old + 1 : base;
}

export function sameContent(a: GameDataBody, b: GameDataBody): boolean {
  return isDeepStrictEqual(a, b);
}
