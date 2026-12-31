# PokiHelp — item icons, clear pickers and a modern weakness card (design)

Date: 2026-12-14. Asked by the user: "When choosing items and nature let it show the icon of the items in same HD pixel art spirit and what the item does, and same for nature it says what each nature does so you choose the right one. The team weakness straight down seems unprofessional: make it more clean, modern and professional."

## 1. Item icons (HD pixel art, drawn in code)
- Every item in champions.json (182: about 92 Mega Stones, about 90 others) gets a 32x32 HD icon in the same style as PixelIconsHd: ramp lit from the top left (h/m/l), 1px ink outline, built with `PixelIconsHd.colourise` or the same approach. No generators, no image files: art lives in Kotlin like the rest.
- Families share one mask, tinted per item:
  - Mega Stone: one round stone with a two-colour swirl; colours are the Mega form's type colours (species.megaItem → its types; single type uses a light/dark pair of the one colour). Z stones (Absolite Z etc.) use the same mask with a small notch or star mark.
  - Berry: one mask. Type-resist berries (Occa, Passho, Wacan, Rindo, Yache, Chople, Kebia, Shuca, Coba, Payapa, Tanga, Charti, Kasib, Haban, Colbur, Babiri, Chilan, Roseli) tint with their resisted type's colour; status/heal berries (Cheri, Chesto, Pecha, Rawst, Aspear, Persim, Lum, Sitrus, Oran, Leppa) get their own fixed colours.
  - Seed (Electric/Grassy/Misty/Psychic Seed), weather Rock (Damp/Heat/Icy/Smooth Rock), Orb (Life/Flame/Toxic/Adrenaline Orb), Herb (Mental/White/Mirror Herb), Gem (Normal Gem), Type booster (Charcoal, Mystic Water, Magnet, Miracle Seed, Never-Melt Ice, Black Belt, Poison Barb, Soft Sand, Sharp Beak, Twisted Spoon, Silver Powder, Hard Stone, Spell Tag, Dragon Fang, Black Glasses, Metal Coat, Silk Scarf, Fairy Feather): family masks tinted by colour or type colour.
  - Own drawings for the competitive staples: Choice Band, Choice Scarf, Choice Specs, Leftovers, Assault Vest, Focus Sash, Rocky Helmet, Weakness Policy, Air Balloon, Eject Button, Red Card, Light Clay, Expert Belt, Covert-style items as present, Quick Claw, Scope Lens, Wide Lens, Zoom Lens, Bright Powder, King's Rock, Iron Ball, Muscle Band, Wise Glasses, Shell Bell, Big Root, Binding Band, Metronome, Light Ball, Leek, Terrain Extender, Shed Shell, Focus Band.
  - Anything else (future items) falls back to a neutral generic bag/item icon — never blank.
- Lookup: `ItemIcons.forItem(id: String, megaTypes: List<String>?): PixelArt` (exact type per the art system). Unit test: every item id in champions.json resolves to a non-fallback icon; masks fit the grid; family tints differ.

## 2. Item picker
- One shared ItemSheet used by the team editor AND the Damage Calc (calc today uses a plain DropdownMenu for Item and Nature: replace it with the sheets).
- Row: 40dp icon tile, item name, full description (no 2-line cut; wraps). Selected item shows a check and selected look. "No item" stays as the clear action. Search stays.
- Sections when the search is empty: "Popular" (the staples list, in a fixed order), then "Berries", "Boosts and orbs" (type boosters, orbs, gems, seeds, herbs, rocks), "Mega Stones", "Other". With a query: flat ranked list.
- Mega holders: calc keeps today's rule (item locked for a Mega species).
- The picker field (team editor "Item") shows the chosen item's icon beside the name; calc item field too.

## 3. Nature picker
- Shared NatureSheet in team editor and calc. Groups by the stat raised: Attack, Sp. Atk, Speed, Defense, Sp. Def, then "No change".
- Row: nature name; a line "▲ Attack  ▼ Sp. Atk" (arrow icons drawn in the pixel style + words, raise in success colour, lower in error colour — icon + word, never colour only); one plain hint: e.g. Adamant "Strong physical attacker that skips special moves". Hints come from a small table (raise stat → role, lower stat → what it gives up); neutral natures: "No stat change".
- Selected nature shows a check. Field value reads "Adamant (▲Atk ▼SpA)".

## 4. Team weaknesses card
- Replace the 18-row vertical list with a type grid: adaptive columns (minimum tile width about 104dp: 2–3 columns on phones, more on tablets).
- Tile: type colour strip/label (TypeChip), then counts as short words: "2 weak", "1 resist", "1 immune"; neutral tiles say "Neutral" and are dimmed. Tile tone: weak spot (weak ≥ 2 and weak > resist + immune) gets a warn icon + "Weak spot" and an error-tinted border; net-resist tiles a success tone. Sort: weak spots, then by weak − (resist + immune) descending, then type order.
- Above the grid: one summary line, e.g. "Biggest risk: Ice, 2 weak and 1 resist." or "No weak spots." Keep the existing explanation text, shortened.
- Same rules: no rounded corners, pixel surfaces, 48dp touch targets where interactive (tiles are not interactive), body ≥ 14sp, no truncation at 320dp/font 1.3, works in dark.

## Rules
House components, no new dependency, AA contrast, contentDescription on icon-only, reduced motion respected, tests updated never deleted.
