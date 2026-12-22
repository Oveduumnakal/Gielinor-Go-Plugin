#!/usr/bin/env python3
"""Generate species.json (attackable OSRS monsters) from the OSRS Wiki Bucket API.

Run from the repo root: python3 scripts/gen-species.py [dump.tar.gz]

Combat styles (issue #85): a species gets STAB, SLASH, CRUSH, RANGED or MAGIC from the first wiki attack style. The
ones the wiki does not decide (no style, Melee, Typeless, All, Dragonfire first) take STAB, SLASH or CRUSH from
scripts/species-melee-style.txt; a line there also wins over the wiki. A species with neither fails the run.

Stats (issue #86): the per-species stat factors live in the "stats" field, written by scripts/gen-species-stats.py,
which reads species.json and evolutions.json. This script keeps the field of every species it already has.

Quest monsters (issue #50, dropped in issue #353): a species whose every wiki row sits on a page of
Category:Quest_monsters (read through the MediaWiki API, list=categorymembers) is left out of species.json and
examine.json, so it never exists in the plugin. scripts/species-quest-add.txt lists names to drop although the wiki does
not flag them, scripts/species-quest-keep.txt names to keep catchable although it does. No "quest" field and no
quest-species.txt are written any more. examine.json (species key to the wiki's examine line, issue #93) is written
beside species.json and kept apart from it. Non-obtainable species the wiki does not flag are listed in
scripts/species-blocklist.txt.

The wiki lists the NPC ids of only some of the NPCs that carry a monster's name (the Goblin page lists 43 of about 150;
the small Monkey Guard is missing). A wild monster is matched to its species by NAME, so any NPC with the name and a
combat level can turn wild. When the optional dump (the abextm/osrs-cache release gen-animations.py reads) is given,
the ids of every NPC in it that has the species' name (any letter case) and a combat level above 0 are added after the
wiki ids. Without it only the wiki ids are written.

Hunter creatures (issue #207): the game gives them no combat level, so no wiki row above lists them. The hand-kept
scripts/species-hunter.json adds them (level = Hunter level, "hunter": true) so a regenerated file keeps them.
"""
import html
import json
import re
import sys
import tarfile
import time
import urllib.parse
import urllib.request

API = "https://oldschool.runescape.wiki/api.php"
OUT = "src/main/resources/com/oveduumnakal/gielinorgo/species.json"
BLOCKLIST = "scripts/species-blocklist.txt"
MELEE_STYLES = "scripts/species-melee-style.txt"
MELEE_STYLE_NAMES = ("STAB", "SLASH", "CRUSH")
QUEST_ADD = "scripts/species-quest-add.txt"
QUEST_KEEP = "scripts/species-quest-keep.txt"
EXAMINE_OUT = "src/main/resources/com/oveduumnakal/gielinorgo/examine.json"
QUEST_CATEGORY = "Category:Quest_monsters"
HUNTER = "scripts/species-hunter.json"
UA = "species-data-script/1.0"
PAGE = 500
QUERY = ("bucket('infobox_monster').select('page_name','name','combat_level','attack_style','attribute',"
         "'attack_speed','size','poisonous','slayer_level','id','examine').limit(%d).offset(%d).run()")

# NPC ids kept per species: those of every wiki row (variant or version) with its name, the row the species' level and
# style come from first, so ids()[0] stays the id the portrait and old saves know. Every id needs animations (see
# gen-animations.py), so there is no small cap any more; this only stops a runaway name (Guard has 232).
MAX_IDS = 300

# The burrowed forms of the wyrms (Wyrm, Shadow Wyrm, Wyrmling). Their model is on another skeleton than the wyrm's
# attacks, so a creature drawn with one is torn apart when it fights. Never listed; the awake form draws the species.
DORMANT_IDS = frozenset((8610, 10398, 13031, 16297))

# Trait rules. Each trait makes one specialty jar work better (see JarType.java). CAVE is not listed here:
# it depends on where the creature is met, not on its species.
FAST_MAX_ATTACK_SPEED = 3
LARGE_MIN_SIZE = 3
UNHOLY_ATTRIBUTES = ("undead", "demon", "vampyre", "shade", "spectral")
FIERY_ATTRIBUTES = ("dragon", "draconic", "fiery")
AQUATIC_WORDS = re.compile(
    r"\b(crab|crabs|kraken|shark|fish|eel|sea|water|waterfiend|swamp|frog|toad|turtle|tortoise|jellyfish|"
    r"dagannoth|lobstrosity|leech|squid|octopus|whirlpool|mogre|newt|penguin|seagull|river|troll fisher|"
    r"wave|tempoross|hydra|crocodile|ammonite|pirate|mermaid|merfolk|ray|eels|snail|sea snake|sea troll)\b",
    re.I)
TRAIT_ORDER = ("FAST", "UNHOLY", "FIERY", "LARGE", "POISONOUS", "SLAYER", "AQUATIC")


def fetch(offset):
    params = urllib.parse.urlencode({"action": "bucket", "format": "json", "query": QUERY % (PAGE, offset)})
    req = urllib.request.Request(API + "?" + params, headers={"User-Agent": UA})
    with urllib.request.urlopen(req, timeout=60) as resp:
        return json.load(resp).get("bucket", [])


def quest_pages():
    """Returns the lowercase titles of the pages in the wiki's quest monster category."""
    titles = set()
    params = {"action": "query", "list": "categorymembers", "cmtitle": QUEST_CATEGORY, "cmlimit": 500,
              "cmnamespace": 0, "format": "json"}
    while True:
        req = urllib.request.Request(API + "?" + urllib.parse.urlencode(params), headers={"User-Agent": UA})
        with urllib.request.urlopen(req, timeout=60) as resp:
            data = json.load(resp)
        for member in data["query"]["categorymembers"]:
            titles.add(page_key(member["title"]))
        if "continue" not in data:
            return titles
        params.update(data["continue"])
        time.sleep(1)


def page_key(title):
    return re.sub(r"\s+", " ", (title or "").replace("_", " ")).strip().lower()


def style_of(styles):
    """Returns STAB, SLASH, CRUSH, RANGED or MAGIC when the first wiki style names one, else None (undecided).

    As before, only the first style listed counts, so a monster listed as Melee, Magic stays a melee monster and gets
    its style from scripts/species-melee-style.txt.
    """
    styles = as_list(styles)
    if not styles:
        return None
    first = str(styles[0]).lower()
    if "magic" in first or "spell" in first:
        return "MAGIC"
    if "range" in first or "ranging" in first:
        return "RANGED"
    for word in ("stab", "slash", "crush"):
        if word in first:
            return word.upper()
    return None


def load_melee_styles(path=MELEE_STYLES):
    """Returns {lowercase name: STYLE} from scripts/species-melee-style.txt (name = STYLE, # starts a comment)."""
    found = {}
    with open(path, encoding="utf-8") as f:
        for number, line in enumerate(f, 1):
            line = line.split("#")[0].strip()
            if not line:
                continue
            name, _, style = line.rpartition("=")
            name, style = name.strip().lower(), style.strip().upper()
            if style not in MELEE_STYLE_NAMES:
                raise SystemExit("%s:%d: %r is not STAB, SLASH or CRUSH" % (path, number, style))
            found[name] = style
    return found


def as_list(value):
    if value is None:
        return []
    return value if isinstance(value, list) else [value]


def as_int(value):
    try:
        return int(as_list(value)[0])
    except (IndexError, TypeError, ValueError):
        return 0


def ids_of(row):
    found = []
    for value in as_list(row.get("id")):
        try:
            npc_id = int(value)
        except (TypeError, ValueError):
            continue
        if npc_id > 0 and npc_id not in found:
            found.append(npc_id)
    return found


def merge_ids(first, more):
    """The ids of the best row, then the ids of the other rows with the same name that it does not have."""
    merged = list(first)
    for npc_id in more:
        if npc_id not in merged:
            merged.append(npc_id)
    return merged


def traits_of(name, row):
    attributes = " ".join(str(a).lower() for a in as_list(row.get("attribute")))
    poison = " ".join(str(p).lower() for p in as_list(row.get("poisonous")))
    speed = as_int(row.get("attack_speed"))
    found = set()
    if 0 < speed <= FAST_MAX_ATTACK_SPEED:
        found.add("FAST")
    if any(word in attributes for word in UNHOLY_ATTRIBUTES):
        found.add("UNHOLY")
    if any(word in attributes for word in FIERY_ATTRIBUTES):
        found.add("FIERY")
    if as_int(row.get("size")) >= LARGE_MIN_SIZE:
        found.add("LARGE")
    if poison and not poison.startswith("no") and "immune" not in poison:
        found.add("POISONOUS")
    if as_int(row.get("slayer_level")) > 1:
        found.add("SLAYER")
    if AQUATIC_WORDS.search(name):
        found.add("AQUATIC")
    return [t for t in TRAIT_ORDER if t in found]


def plain_text(value):
    """A wiki value in plain words: no tags, links, HTML codes, bold or italic marks, bullets or [sic] notes (#594).

    The codes are decoded after the tags are gone, so a "#" inside a code is never taken for a page anchor.
    """
    text = re.sub(r"<br\s*/?>", " ", str(value or ""))
    text = re.sub(r"<[^>]*>", "", text)
    text = re.sub(r"\[\[(?:[^|\]]*\|)?([^\]]*)\]\]", r"\1", text)
    text = html.unescape(text)
    text = text.replace("[sic]", "").replace("'''", "").replace("''", "").replace("\u2022", " ")
    return re.sub(r"\s+", " ", text).strip()


def examine_of(row):
    """The first non-empty examine line of a wiki row in plain words, or an empty string."""
    for value in as_list(row.get("examine")):
        text = plain_text(value)
        if text:
            return text
    return ""


def clean_name(name):
    return plain_text(name).split("#")[0].strip()


def record(entry, stats=None):
    name, level, style, traits, ids = entry[:5]
    data = {"name": name, "level": level, "style": style}
    if traits:
        data["traits"] = traits
    if ids:
        data["ids"] = ids
    if len(entry) > 5 and entry[5]:
        data["hunter"] = True
    if stats:
        data["stats"] = stats
    return data


def hunter_entries(taken, path=HUNTER):
    """Returns the Hunter creatures of scripts/species-hunter.json as species entries flagged as Hunter (issue #207).

    The game gives them no combat level, so the wiki rows above never include them and level is the Hunter level. The
    run fails when a name is also a wiki species, as the hunter file would then hide it. gen-hunter-species.py merges
    the same file into the current species.json without the network.
    """
    with open(path, encoding="utf-8") as f:
        rows = json.load(f)
    clash = sorted(r["name"] for r in rows if r["name"].lower() in taken)
    if clash:
        raise SystemExit("%s names species the wiki already lists: %s" % (path, clash))
    return [(r["name"], r["level"], r["style"], r.get("traits", []), r["ids"], True) for r in rows]


def kept_stats(path=OUT):
    """Returns {lowercase name: [h, a, d, s]} from the current species.json, so a regenerated file keeps its stats.

    gen-species-stats.py writes the stats; run it again after this script when the wiki rows or levels changed.
    """
    try:
        with open(path, encoding="utf-8") as f:
            return {d["name"].lower(): d["stats"] for d in json.load(f) if d.get("stats")}
    except (OSError, ValueError, KeyError):
        return {}


NPC_DEF = re.compile(r"(?:^|/)npc_defs/(\d+)\.json$")


def dump_ids(path):
    """Maps a lowercase NPC name to the sorted ids of the NPCs in the dump that have it and a combat level."""
    found = {}
    with tarfile.open(path, "r:*") as tar:
        for member in tar:
            match = NPC_DEF.search(member.name)
            if not match:
                continue
            definition = json.load(tar.extractfile(member))
            name = str(definition.get("name") or "").strip().lower()
            if name and (definition.get("combatLevel") or 0) > 0:
                found.setdefault(name, []).append(int(match.group(1)))
    return {name: sorted(ids) for name, ids in found.items()}


def load_blocklist(path=BLOCKLIST):
    """Returns the lowercase names listed in the file, skipping blank lines and # comments."""
    with open(path, encoding="utf-8") as f:
        lines = [line.split("#")[0].strip().lower() for line in f]
    return {line for line in lines if line}


def resolve_styles(entries):
    """Gives every species its style from the wiki, or from the melee style file where the wiki has none.

    A line in the file also wins over the wiki (the generator prints each such override). A species with no wiki style
    and no line fails the run.
    """
    chosen = load_melee_styles()
    missing = [e[0] for e in entries if e[2] is None and e[0].lower() not in chosen]
    if missing:
        print("species-melee-style.txt has no line for %d species:" % len(missing), file=sys.stderr)
        print("\n".join(missing), file=sys.stderr)
        raise SystemExit("nothing written")
    known = {e[0].lower() for e in entries}
    unknown = sorted(set(chosen) - known)
    if unknown:
        print("species-melee-style.txt names no known species (ignored):", unknown)
    for e in entries:
        if e[2] is not None and e[0].lower() in chosen and chosen[e[0].lower()] != e[2]:
            print("override: %s is %s on the wiki, %s here" % (e[0], e[2], chosen[e[0].lower()]))
    return [(e[0], e[1], chosen.get(e[0].lower(), e[2])) + e[3:] for e in entries]


def usable_rows(rows, blocked_names, blocked=None):
    """Yields (key, name, page, level, row) for every wiki row that can describe a species.

    Variants from special pages (minigames, unused, historical) inflate levels, so when a name has rows on its own main
    page, only those rows are used. gen-species-stats.py picks the same rows, so a species' stats and its level come
    from one row.
    """
    main_names = {clean_name(r.get("name")).lower() for r in rows
                  if clean_name(r.get("name")).lower() == clean_name(r.get("page_name")).lower()}
    for row in rows:
        name = clean_name(row.get("name") or row.get("page_name"))
        page = clean_name(row.get("page_name")).lower()
        if name.lower() in blocked_names or page in blocked_names:
            if blocked is not None:
                blocked.add(name.lower() if name.lower() in blocked_names else page)
            continue
        if name.lower() in main_names and page != name.lower():
            continue
        if re.search(r"\((unused|historical)", row.get("page_name") or "", re.I):
            continue
        try:
            level = int(row.get("combat_level"))
        except (TypeError, ValueError):
            continue
        if not name or level < 1 or any(c in name for c in "[]{}<>|()"):
            continue
        yield name.lower(), name, page, level, row


def is_quest(key, row_pages, quest_titles, quest_add, quest_keep):
    """True when the wiki puts every row of the species in the quest category, or the add file names it."""
    if key in quest_keep:
        return False
    if key in quest_add:
        return True
    pages = row_pages.get(key, set())
    return bool(pages) and pages <= quest_titles


def main():
    blocked_names = load_blocklist()
    blocked = set()
    quest_titles = quest_pages()
    quest_add = load_blocklist(QUEST_ADD)
    quest_keep = load_blocklist(QUEST_KEEP)
    row_pages = {}
    rows = []
    offset = 0
    while True:
        page = fetch(offset)
        if not page:
            break
        rows.extend(page)
        offset += PAGE
        time.sleep(1)
    best = {}
    examines = {}
    for key, name, page, level, row in usable_rows(rows, blocked_names, blocked):
        row_pages.setdefault(key, set()).add(page_key(row.get("page_name")))
        row_ids = ids_of(row)
        examine = examine_of(row)
        if examine and (key not in best or level > best[key][1] or key not in examines):
            examines[key] = examine
        if key not in best or level > best[key][1]:
            kept = best[key][4] if key in best else []
            best[key] = (name, level, style_of(row.get("attack_style")), traits_of(name, row),
                           merge_ids(row_ids, kept))
        else:
            best[key] = best[key][:4] + (merge_ids(best[key][4], row_ids),)
    entries = sorted(best.values(), key=lambda e: e[0].lower())
    entries = resolve_styles(entries)
    entries = [e for e in entries if not is_quest(e[0].lower(), row_pages, quest_titles, quest_add, quest_keep)]
    if len(sys.argv) > 1:
        extra = dump_ids(sys.argv[1])
        entries = [e[:4] + (merge_ids(e[4], extra.get(e[0].lower(), [])),) + e[5:] for e in entries]
    entries = [e[:4] + ([i for i in e[4] if i not in DORMANT_IDS][:MAX_IDS],) + e[5:] for e in entries]
    entries += hunter_entries({e[0].lower() for e in entries})
    entries.sort(key=lambda e: e[0].lower())
    stats = kept_stats()
    with open(OUT, "w", encoding="utf-8") as f:
        f.write("[\n")
        f.write(",\n".join(json.dumps(record(e, stats.get(e[0].lower())), separators=(",", ":"), ensure_ascii=False) for e in entries))
        f.write("\n]\n")
    with open(EXAMINE_OUT, "w", encoding="utf-8") as f:
        f.write("{\n")
        f.write(",\n".join(json.dumps(e[0].lower(), ensure_ascii=False) + ":" + json.dumps(
            examines[e[0].lower()], ensure_ascii=False) for e in entries if e[0].lower() in examines))
        f.write("\n}\n")
    print("species:", len(entries))
    print("with examine:", sum(1 for e in entries if e[0].lower() in examines))
    for s in ("STAB", "SLASH", "CRUSH", "RANGED", "MAGIC"):
        print(s, sum(1 for e in entries if e[2] == s))
    print("from the melee style file:", sum(1 for e in entries if e[0].lower() in load_melee_styles()))
    for t in TRAIT_ORDER:
        print(t, sum(1 for e in entries if t in e[3]))
    print("with ids", sum(1 for e in entries if e[4]))
    print("blocked:", len(blocked), sorted(blocked))
    print("review:", [e[0] for e in entries if any(c.isdigit() for c in e[0]) or not e[4]])


if __name__ == "__main__":
    main()
