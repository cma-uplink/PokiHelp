import { readFileSync } from "node:fs";
import AjvModule from "ajv";
import type { GameData } from "./types.ts";

const schema = JSON.parse(readFileSync(new URL("../schema.json", import.meta.url), "utf8"));
// ajv is CommonJS; under Node ESM the class may sit on .default.
const Ajv = ((AjvModule as any).default ?? AjvModule) as typeof AjvModule;
const checkSchema = new (Ajv as any)({ allErrors: true }).compile(schema);

export interface ValidateOptions { minLegal?: number; maxLegal?: number; requiredUpcoming?: string[] }

/** Returns a list of problems; an empty list means the data is publishable. */
export function validate(data: unknown, opts: ValidateOptions = {}): string[] {
  const { minLegal = 300, maxLegal = 500, requiredUpcoming = [] } = opts;
  if (!checkSchema(data)) {
    return (checkSchema.errors ?? []).map((e) => `schema ${e.instancePath || "/"} ${e.message}`);
  }
  const d = data as GameData;
  const problems: string[] = [];
  const types = new Set(Object.keys(d.typeChart));
  for (const row of Object.values(d.typeChart)) for (const t of Object.keys(row)) types.add(t);
  const moves = new Set(d.moves.map((m) => m.id));
  const abilities = new Set(d.abilities.map((a) => a.id));
  const items = new Set(d.items.map((i) => i.id));
  const ids = new Set(d.species.map((s) => s.id));

  for (const s of d.species) {
    for (const t of s.types) if (!types.has(t)) problems.push(`${s.id}: unknown type ${t}`);
    for (const m of s.learnset) if (!moves.has(m)) problems.push(`${s.id}: unknown move ${m}`);
    for (const a of [s.abilities["0"], s.abilities["1"], s.abilities.H]) {
      if (a !== null && !abilities.has(a)) problems.push(`${s.id}: unknown ability ${a}`);
    }
    if (s.megaItem !== null && !items.has(s.megaItem)) problems.push(`${s.id}: unknown item ${s.megaItem}`);
  }
  for (const m of d.moves) if (!types.has(m.type)) problems.push(`move ${m.id}: unknown type ${m.type}`);

  const legal = d.species.filter((s) => s.status === "legal").length;
  if (legal < minLegal || legal > maxLegal) problems.push(`legal species count ${legal} outside ${minLegal}-${maxLegal}`);
  for (const id of requiredUpcoming) if (!ids.has(id)) problems.push(`missing upcoming species ${id}`);
  return problems;
}
