#!/usr/bin/env python3
"""Generate locations.json (where each species is found) from the OSRS Wiki, issue #519.

Run from the repo root after gen-species.py: python3 scripts/gen-locations.py

Each monster page lists its spawns as {{LocLine}} templates with a location name and one coordinate pair per spawn;
a page without them may name a place in its infobox. This keeps, for every species in species.json, the two or three places with the most spawns, short enough for one line
of the Creature Log. Lines whose "name" parameter is the species are preferred, since one page can list several
monsters. A species whose page names no place is left out: the Creature Log then shows no place for it.
"""
import html
import json
import re
import sys
import time
import urllib.parse
import urllib.request

API = "https://oldschool.runescape.wiki/api.php"
SPECIES = "src/main/resources/com/oveduumnakal/gielinorgo/species.json"
OUT = "src/main/resources/com/oveduumnakal/gielinorgo/locations.json"
UA = "species-data-script/1.0"
BATCH = 50
MAX_PLACES = 3
MAX_LENGTH = 64


def get(params):
    request = urllib.request.Request(API + "?" + urllib.parse.urlencode(params), headers={"User-Agent": UA})
    with urllib.request.urlopen(request, timeout=60) as response:
        return json.load(response)


def pages(titles):
    """Returns {requested title: wikitext} for the titles that have a page, following redirects."""
    params = {"action": "query", "prop": "revisions", "rvslots": "main", "rvprop": "content", "redirects": 1,
              "format": "json", "titles": "|".join(titles)}
    texts = {}
    renamed = {}
    while True:
        data = get(params)
        query = data.get("query", {})
        for step in query.get("normalized", []) + query.get("redirects", []):
            renamed[step["from"]] = step["to"]
        for page in query.get("pages", {}).values():
            if "revisions" in page:
                texts[page["title"]] = page["revisions"][0]["slots"]["main"]["*"]
        if "continue" not in data:
            break
        params.update(data["continue"])
        time.sleep(1)

    found = {}
    for title in titles:
        target = title
        for _ in range(4):
            target = renamed.get(target, target)
        if target in texts:
            found[title] = texts[target]
    return found


def templates(text, name):
    """Yields the inside of every {{name ...}} template, nested braces included."""
    start = text.find("{{" + name)
    while start >= 0:
        depth = 0
        at = start
        while at < len(text) - 1:
            if text[at:at + 2] == "{{":
                depth += 1
                at += 2
            elif text[at:at + 2] == "}}":
                depth -= 1
                at += 2
                if depth == 0:
                    break
            else:
                at += 1
        yield text[start + 2:at - 2]
        start = text.find("{{" + name, at)


def params_of(inside):
    """Splits a template's inside at the pipes that are not inside a link or a nested template."""
    parts = []
    depth = 0
    last = 0
    at = 0
    while at < len(inside):
        if inside[at:at + 2] in ("{{", "[["):
            depth += 1
            at += 2
            continue
        if inside[at:at + 2] in ("}}", "]]"):
            depth -= 1
            at += 2
            continue
        if inside[at] == "|" and depth == 0:
            parts.append(inside[last:at])
            last = at + 1
        at += 1
    parts.append(inside[last:])
    return parts[1:]


def clean(place):
    """Turns a location's wikitext into plain words."""
    place = re.sub(r"<ref[^>]*/>|<ref[^>]*>.*?</ref>|<!--.*?-->", "", place, flags=re.S)
    place = re.split(r"<br\s*/?>|\n", place.strip())[0]
    place = re.sub(r"\[\[(?:File|Image):[^\]]*\]\]", "", place)
    place = re.sub(r"\[\[(?:[^\]|]*\|)?([^\]|]*)\]\]", r"\1", place)
    place = re.sub(r",?\s*(?:on the\s+)?\{\{[Ff]loor[Nn]umber\|[^}]*\}\}(?:\s*floor)?", "", place)
    while "{{" in place:
        shorter = re.sub(r"\{\{[^{}]*\}\}", "", place)
        if shorter == place:
            break
        place = shorter
    place = re.sub(r"<[^>]+>", "", place).replace("'''", "").replace("''", "")
    place = re.sub(r"\s*\([^()]*\)", "", place)
    place = html.unescape(place).replace("\u2013", "-").replace("\u2014", "-").replace("\xa0", " ")
    place = re.sub(r"\s+", " ", place).strip(" ,;:.-*")
    if not place or "{" in place or "[" in place:
        return None
    return place[0].upper() + place[1:]


def spawns(text, species):
    """Returns [(place, spawn count)] for the species, most spawns first."""
    rows = []
    for inside in templates(text, "LocLine"):
        named = {}
        count = 0
        for part in params_of(inside):
            part = part.strip()
            if re.match(r"(x\s*[:=]\s*)?\d+\s*,", part):
                count += 1
            elif "=" in part:
                key, value = part.split("=", 1)
                named[key.strip().lower()] = value.strip()
        place = clean(named.get("location", ""))
        if place:
            rows.append((clean(named.get("name", "")) or "", place, max(1, count)))

    own = [row for row in rows if row[0].lower() == species.lower()]
    totals = {}
    for _, place, count in own or rows:
        key = place.lower()
        label, total = totals.get(key, (place, 0))
        totals[key] = (label, total + count)
    return sorted(totals.values(), key=lambda entry: -entry[1])


def infobox_places(text):
    """Returns the places the page's infobox names, for a monster with no spawn table."""
    match = re.search(r"^[ \t]*\|[ \t]*location1?[ \t]*=[ \t]*([^|\s].*)$", text, re.M)
    place = clean(match.group(1)) if match else None
    return [(place, 1)] if place and place.lower() not in ("no", "n/a", "none", "unknown", "various") else []


def line(places):
    """Joins the best places into one short line."""
    chosen = []
    for place, _ in places:
        if len(chosen) == MAX_PLACES:
            break
        if len(", ".join(chosen + [place])) <= MAX_LENGTH:
            chosen.append(place)
    return ", ".join(chosen) if chosen else places[0][0][:MAX_LENGTH].rstrip()


def main():
    with open(SPECIES, encoding="utf-8") as handle:
        names = [species["name"] for species in json.load(handle)]

    found = {}
    for start in range(0, len(names), BATCH):
        batch = names[start:start + BATCH]
        for name, text in pages(batch).items():
            places = spawns(text, name) or infobox_places(text)
            if places:
                found[name] = line(places)
        print("%d/%d" % (min(start + BATCH, len(names)), len(names)), file=sys.stderr)
        time.sleep(1)

    with open(OUT, "w", encoding="utf-8") as handle:
        body = ",\n".join(" %s: %s" % (json.dumps(name, ensure_ascii=False), json.dumps(found[name],
                          ensure_ascii=False)) for name in sorted(found))
        handle.write("{\n" + body + "\n}\n")
    print("%d of %d species have a place" % (len(found), len(names)))


if __name__ == "__main__":
    main()
