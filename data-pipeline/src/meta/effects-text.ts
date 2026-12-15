import type { EffectKind } from "./types.ts";

type Links = { moves?: string; abilities?: string; items?: string };

/**
 * Our own wording for each effect. [checks] must all match Showdown's Champions code for it, so a balance change fails the
 * build instead of leaving a wrong number here. [causes] and [blocks] are space-separated ids the generator cannot see.
 */
export interface EffectText {
  id: string; kind: EffectKind; name: string; summary: string; details: string[];
  checks: RegExp[]; causes?: Links; blocks?: Links;
}

const ANY_STATUS = { moves: "healbell healingwish mistyterrain safeguard substitute", abilities: "flowerveil healer hydration leafguard naturalcure shedskin" };
const status = (extra: string) => ({ ...ANY_STATUS, moves: `${ANY_STATUS.moves} ${extra}` });
const SOMETIMES_NOTE = "Some abilities help only at times: Leaf Guard in sun, Hydration in rain, Flower Veil for Grass types, Natural Cure on switching out. Healer (allies only) and Shed Skin work by chance.";
const PROTECT_NOTE = "As a move's added effect, it is also stopped by Shield Dust.";
const SCREEN_NOTES = ["Critical hits and Infiltrator ignore it.", "Lasts 5 turns, or 8 if the user holds Light Clay."];
const TERRAIN_NOTES = ["Lasts 5 turns, or 8 if the Pokémon that set it holds Terrain Extender.", "A new terrain replaces the old one."];
const WEAK_SUN_MOVES = "Solar Beam and Solar Blade have half power. Synthesis, Morning Sun and Moonlight heal only 1/4 of max HP.";

export const EFFECTS: EffectText[] = [
  {
    id: "brn", kind: "status", name: "Burn",
    summary: "Loses 1/16 of max HP each turn, and its physical moves deal half damage.",
    details: [
      "Fire types can't be burned.",
      "Guts skips the damage cut and raises Attack by 1.5× instead. Facade is not weakened either.",
      "Magic Guard stops the HP loss but not the weaker physical moves. Heatproof halves the HP loss.",
      PROTECT_NOTE,
      SOMETIMES_NOTE,
    ],
    checks: [/baseMaxhp \/ 16\b/, /"brn" && move\.category === "Physical" && !pokemon\.hasAbility\("guts"\)/, /baseDamage, 0\.5\)/],
    causes: { abilities: "synchronize" }, blocks: status("rest"),
  },
  {
    id: "par", kind: "status", name: "Paralysis",
    summary: "Halves Speed, and each turn there is a 1 in 8 chance the Pokémon can't move.",
    details: [
      "The chance to lose a turn is 12.5% in Champions. In Scarlet and Violet it is 25%.",
      "The Speed cut is applied last, after things like Tailwind and Choice Scarf.",
      "Electric types can't be paralyzed.",
      "Quick Feet skips the Speed cut and raises Speed by 1.5× instead.",
      PROTECT_NOTE,
      SOMETIMES_NOTE,
    ],
    checks: [/randomChance\(1, 8\)/, /spe \* 50 \/ 100/],
    causes: { abilities: "synchronize" }, blocks: status("rest"),
  },
  {
    id: "psn", kind: "status", name: "Poison",
    summary: "Loses 1/8 of max HP each turn.",
    details: [
      "Poison and Steel types can't be poisoned, unless the attacker has Corrosion.",
      "Poison Heal restores 1/8 of max HP instead. Magic Guard stops the HP loss.",
      PROTECT_NOTE,
      SOMETIMES_NOTE,
    ],
    checks: [/baseMaxhp \/ 8\b/],
    causes: { abilities: "synchronize" }, blocks: status("rest"),
  },
  {
    id: "tox", kind: "status", name: "Bad poison",
    summary: "Loses 1/16 of max HP on the first turn, then 1/16 more each turn.",
    details: [
      "After a switch the count starts again at 1/16, but the Pokémon stays badly poisoned.",
      "Poison and Steel types can't be badly poisoned, unless the attacker has Corrosion.",
      "Poison Heal restores 1/8 of max HP instead. Magic Guard stops the HP loss.",
      SOMETIMES_NOTE,
    ],
    checks: [/baseMaxhp \/ 16, 1\) \* this\.effectState\.stage/, /onSwitchIn\(\) \{\s*this\.effectState\.stage = 0/],
    causes: { abilities: "synchronize" }, blocks: status("rest"),
  },
  {
    id: "slp", kind: "status", name: "Sleep",
    summary: "Can't move for one or two turns.",
    details: [
      "The first turn is always lost. On the second there is a 1 in 3 chance to wake up and move, and by the third it is always awake.",
      "In Scarlet and Violet sleep can last up to three turns.",
      "Rest always costs two turns. With Early Bird the count runs twice as fast.",
      "Snore and Sleep Talk can be used while asleep.",
      "Yawn puts the target to sleep at the end of the next turn, unless it switches out.",
      "Grass types and Overcoat are immune to powder moves such as Sleep Powder and Spore.",
      SOMETIMES_NOTE,
    ],
    checks: [/sample\(\[2, 3, 3\]\)/, /hasAbility\("earlybird"\)/, /sleepUsable/],
    blocks: status("electricterrain uproar worryseed"),
  },
  {
    id: "frz", kind: "status", name: "Freeze",
    summary: "Can't move. Each turn there is a 1 in 4 chance to thaw, and it always thaws by the third turn.",
    details: [
      "In Scarlet and Violet the chance is 20% and there is no turn limit.",
      "Ice types can't be frozen, and nobody can be frozen while the sun is out.",
      "Being hit by a Fire-type attack thaws the target. Some moves, such as Scald and Flare Blitz, thaw the user.",
      PROTECT_NOTE,
      SOMETIMES_NOTE,
    ],
    checks: [/startTime = 3\b/, /randomChance\(1, 4\)/, /time <= 0/, /move\.type === "Fire"/],
    blocks: status("sunnyday"),
  },
  {
    id: "confusion", kind: "status", name: "Confusion",
    summary: "Each turn there is a 33% chance the Pokémon hurts itself instead of moving.",
    details: [
      "Lasts one to four turns and ends on a switch.",
      "The hit on itself works like a typeless 40-power physical move.",
      "It can come on top of a burn, sleep or any other status.",
      "Outrage, Petal Dance, Thrash and Raging Fury confuse their own user when they run out, after two or three turns.",
    ],
    checks: [/randomChance\(33, 100\)/, /random\(min, 6\)/, /getConfusionDamage\(pokemon, 40\)/],
    causes: { moves: "outrage petaldance ragingfury thrash" }, blocks: { moves: "mistyterrain safeguard substitute" },
  },
  {
    id: "flinch", kind: "status", name: "Flinch",
    summary: "Loses its move for this turn only.",
    details: [
      "It only works when the attacker moves before the target.",
      "Fake Out always makes the target flinch, but only on the user's first turn out.",
      "King's Rock and Stench add a 10% chance to attacks that can't already cause it.",
      "Steadfast raises Speed by one stage after a flinch.",
    ],
    checks: [/duration: 1\b/],
    blocks: { moves: "substitute", abilities: "shielddust" },
  },
  {
    id: "sunnyday", kind: "weather", name: "Sun",
    summary: "Fire moves deal 1.5× damage and Water moves deal half.",
    details: [
      "Lasts 5 turns, or 8 if the Pokémon that set it holds Heat Rock.",
      "Nobody can be frozen.",
      "Solar Beam and Solar Blade need no charge turn. Synthesis, Morning Sun and Moonlight heal 2/3 of max HP.",
      "Thunder and Hurricane drop to 50% accuracy.",
      "Chlorophyll doubles Speed.",
      "A Pokémon with Mega Sol uses its own moves as if the sun were out.",
    ],
    checks: [/duration: 5\b/, /heatrock"\)\) \{\s*return 8/, /"Fire"\) \{[^}]*chainModify\(1\.5\)/, /"Water"\) \{[^}]*chainModify\(0\.5\)/, /type === "frz"\) return false/],
  },
  {
    id: "raindance", kind: "weather", name: "Rain",
    summary: "Water moves deal 1.5× damage and Fire moves deal half.",
    details: [
      "Lasts 5 turns, or 8 if the Pokémon that set it holds Damp Rock.",
      "Thunder and Hurricane never miss. Electro Shot needs no charge turn.",
      "Swift Swim doubles Speed.",
      WEAK_SUN_MOVES,
    ],
    checks: [/duration: 5\b/, /damprock"\)\) \{\s*return 8/, /"Water"\) \{[^}]*chainModify\(1\.5\)/, /"Fire"\) \{[^}]*chainModify\(0\.5\)/],
  },
  {
    id: "sandstorm", kind: "weather", name: "Sandstorm",
    summary: "Every Pokémon except Rock, Ground and Steel types loses 1/16 of max HP each turn.",
    details: [
      "Rock types get 1.5× Special Defense.",
      "Lasts 5 turns, or 8 if the Pokémon that set it holds Smooth Rock.",
      "Sand Rush doubles Speed. Sand Force raises Rock, Ground and Steel moves by 1.3×.",
      WEAK_SUN_MOVES,
    ],
    checks: [/duration: 5\b/, /smoothrock"\)\) \{\s*return 8/, /baseMaxhp \/ 16\b/, /hasType\("Rock"\)[^}]*spd, 1\.5\)/],
  },
  {
    id: "snowscape", kind: "weather", name: "Snow",
    summary: "Ice types get 1.5× Defense. Snow deals no damage.",
    details: [
      "Lasts 5 turns, or 8 if the Pokémon that set it holds Icy Rock.",
      "Blizzard never misses, and Aurora Veil can only be used in snow.",
      "Slush Rush doubles Speed.",
      WEAK_SUN_MOVES,
    ],
    checks: [/duration: 5\b/, /icyrock"\)\) \{\s*return 8/, /hasType\("Ice"\)[^}]*def, 1\.5\)/],
  },
  {
    id: "electricterrain", kind: "terrain", name: "Electric Terrain",
    summary: "Electric moves used by Pokémon on the ground get 1.3× power, and Pokémon on the ground can't fall asleep.",
    details: [
      "Rising Voltage doubles its power against a target on the ground.",
      "Surge Surfer doubles Speed.",
      "Flying types and Pokémon with Levitate or an Air Balloon are not on the ground.",
      ...TERRAIN_NOTES,
    ],
    checks: [/duration: 5\b/, /terrainextender"\)\) \{\s*return 8/, /"Electric"[^}]*chainModify\(\[5325, 4096\]\)/, /status\.id === "slp"/],
  },
  {
    id: "grassyterrain", kind: "terrain", name: "Grassy Terrain",
    summary: "Grass moves used by Pokémon on the ground get 1.3× power, and Pokémon on the ground heal 1/16 of max HP each turn.",
    details: [
      "Earthquake and Bulldoze deal half damage to targets on the ground.",
      "Grassy Glide gets +1 priority when its user is on the ground.",
      "Flying types and Pokémon with Levitate or an Air Balloon are not on the ground.",
      ...TERRAIN_NOTES,
    ],
    checks: [/duration: 5\b/, /terrainextender"\)\) \{\s*return 8/, /"Grass"[^}]*chainModify\(\[5325, 4096\]\)/, /baseMaxhp \/ 16\b/, /"earthquake", "bulldoze", "magnitude"\][^}]*chainModify\(0\.5\)/],
  },
  {
    id: "mistyterrain", kind: "terrain", name: "Misty Terrain",
    summary: "Pokémon on the ground can't get a status or become confused, and take half damage from Dragon moves.",
    details: [
      "It does not cure a status that is already there.",
      "Misty Explosion gets 1.5× power when its user is on the ground.",
      "Flying types and Pokémon with Levitate or an Air Balloon are not on the ground.",
      ...TERRAIN_NOTES,
    ],
    checks: [/duration: 5\b/, /terrainextender"\)\) \{\s*return 8/, /"Dragon"[^}]*chainModify\(0\.5\)/, /status\.id === "confusion"/, /onSetStatus/],
  },
  {
    id: "psychicterrain", kind: "terrain", name: "Psychic Terrain",
    summary: "Psychic moves used by Pokémon on the ground get 1.3× power, and Pokémon on the ground can't be hit by a foe's priority moves.",
    details: [
      "Expanding Force gets 1.5× power and hits both foes when its user is on the ground.",
      "This stops Fake Out, Sucker Punch and status moves sped up by Prankster.",
      "Flying types and Pokémon with Levitate or an Air Balloon are not on the ground.",
      ...TERRAIN_NOTES,
    ],
    checks: [/duration: 5\b/, /terrainextender"\)\) \{\s*return 8/, /"Psychic"[^}]*chainModify\(\[5325, 4096\]\)/, /effect\.priority <= 0\.1/],
  },
  {
    id: "trickroom", kind: "field", name: "Trick Room",
    summary: "For 5 turns, slower Pokémon move first.",
    details: [
      "Priority still comes first: only moves with the same priority are turned around.",
      "The turn it is used counts as the first of the five.",
      "Using Trick Room again ends it early.",
    ],
    checks: [/duration: 5\b/, /onFieldRestart[^}]*removePseudoWeather\("trickroom"\)/],
  },
  {
    id: "tailwind", kind: "field", name: "Tailwind",
    summary: "Doubles the Speed of the user's side for 4 turns.",
    details: ["The turn it is used counts as the first of the four.", "Court Change swaps it to the other side."],
    checks: [/duration: 4\b/, /onModifySpe\([^}]*chainModify\(2\)/],
  },
  {
    id: "reflect", kind: "field", name: "Reflect",
    summary: "Physical moves deal 1/3 less damage to the user's side in Doubles, and half as much in Singles.",
    details: SCREEN_NOTES,
    checks: [/duration: 5\b/, /lightclay"\)\) \{\s*return 8/, /"Physical"/, /\[2732, 4096\]/, /chainModify\(0\.5\)/, /\.crit && !move\.infiltrates/],
    blocks: { abilities: "infiltrator" },
  },
  {
    id: "lightscreen", kind: "field", name: "Light Screen",
    summary: "Special moves deal 1/3 less damage to the user's side in Doubles, and half as much in Singles.",
    details: SCREEN_NOTES,
    checks: [/duration: 5\b/, /lightclay"\)\) \{\s*return 8/, /"Special"/, /\[2732, 4096\]/, /chainModify\(0\.5\)/, /\.crit && !move\.infiltrates/],
    blocks: { abilities: "infiltrator" },
  },
  {
    id: "auroraveil", kind: "field", name: "Aurora Veil",
    summary: "Physical and special moves deal 1/3 less damage to the user's side in Doubles, and half as much in Singles.",
    details: ["It can only be used in snow, but stays when the snow ends.", "It does not add to Reflect or Light Screen.", ...SCREEN_NOTES],
    checks: [/duration: 5\b/, /lightclay"\)\) \{\s*return 8/, /\[2732, 4096\]/, /chainModify\(0\.5\)/, /\.crit && !move\.infiltrates/, /getSideCondition\("reflect"\)/],
    blocks: { abilities: "infiltrator" },
  },
  {
    id: "safeguard", kind: "field", name: "Safeguard",
    summary: "For 5 turns, the user's side can't be given a status or confusion by other Pokémon.",
    details: ["It does not cure a status that is already there.", "Rest, Flame Orb and Toxic Orb still work on their own user.", "Moves from a foe with Infiltrator go through it."],
    checks: [/duration: 5\b/, /infiltrates/, /target !== source/, /status\.id === "confusion"/],
    blocks: { abilities: "infiltrator" },
  },
  {
    id: "gravity", kind: "field", name: "Gravity",
    summary: "For 5 turns every Pokémon is on the ground, and moves are 1.67× as accurate.",
    details: [
      "Ground moves hit Flying types and Pokémon with Levitate or an Air Balloon.",
      "Moves that leave the ground, such as Fly, Bounce and High Jump Kick, can't be used.",
    ],
    checks: [/duration: 5\b/, /\[6840, 4096\]/, /flags\["gravity"\]/],
  },
  {
    id: "wonderroom", kind: "field", name: "Wonder Room",
    summary: "For 5 turns, every Pokémon's Defense and Special Defense are swapped.",
    details: ["Using Wonder Room again ends it early."],
    checks: [/duration: 5\b/, /onFieldRestart[^}]*removePseudoWeather\("wonderroom"\)/],
  },
  {
    id: "magicroom", kind: "field", name: "Magic Room",
    summary: "For 5 turns, held items have no effect.",
    details: ["Using Magic Room again ends it early."],
    checks: [/duration: 5\b/, /onFieldRestart[^}]*removePseudoWeather\("magicroom"\)/],
  },
  {
    id: "stealthrock", kind: "field", name: "Stealth Rock",
    summary: "Pokémon that switch in on that side lose HP, based on how weak they are to Rock.",
    details: ["Normal damage is 1/8 of max HP. It goes from 1/32 with a double resistance to 1/2 with a double weakness.", "It stays until it is removed."],
    checks: [/maxhp \* 2 \*\* typeMod \/ 8/],
    blocks: { moves: "courtchange", abilities: "magicbounce" },
  },
  {
    id: "spikes", kind: "field", name: "Spikes",
    summary: "Pokémon on the ground that switch in on that side lose HP.",
    details: ["One layer takes 1/8 of max HP, two take 1/6 and three take 1/4.", "Flying types are safe.", "It stays until it is removed."],
    checks: [/\[0, 3, 4, 6\]/, /maxhp \/ 24/],
    blocks: { moves: "courtchange", abilities: "magicbounce" },
  },
  {
    id: "toxicspikes", kind: "field", name: "Toxic Spikes",
    summary: "Pokémon on the ground that switch in on that side are poisoned.",
    details: [
      "One layer poisons. Two layers badly poison.",
      "A Poison type on the ground removes the spikes when it switches in.",
      "Flying and Steel types are safe.",
      "It stays until it is removed.",
    ],
    checks: [/layers >= 2\) \{\s*pokemon\.trySetStatus\("tox"/, /hasType\("Poison"\)/, /hasType\("Steel"\)/],
    blocks: { moves: "courtchange", abilities: "magicbounce" },
  },
  {
    id: "stickyweb", kind: "field", name: "Sticky Web",
    summary: "Pokémon on the ground that switch in on that side lose one stage of Speed.",
    details: ["Flying types are safe.", "It stays until it is removed."],
    checks: [/spe: -1/],
    blocks: { moves: "courtchange", abilities: "magicbounce", items: "whiteherb" },
  },
];
