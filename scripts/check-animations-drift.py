#!/usr/bin/env python3
"""Checks animations.json against a newer game cache, so a game update that moves an animation is noticed.

animations.json is made by gen-animations.py from one osrs-cache dump. The game keeps changing: an NPC is redefined
with other standing or walking sequences, or a sequence is removed or turns Maya based (a Maya animation does not play
on a model that is not an NPC). This script reads a newer dump and reports, for every NPC id in the file:
  - the NPC is gone from the dump,
  - its standing or walking sequence differs from the file,
  - any sequence of its row is missing from the dump, or its attack, defend, death or second attack is Maya based
    (gen-animations.py never picks one of those, except the ones in MAYA_ALLOWED; a standing or walking sequence may be,
    as the live NPC plays it).
Run from the repo root:
    python3 -I scripts/check-animations-drift.py dump.tar.gz
The dump is the `dump-*.tar.gz` asset of the latest release of https://github.com/abextm/osrs-cache. The exit code is
1 when anything drifted, 0 when the file still matches, and 2 when the dump could not be read (so an empty or wrong
file never passes as "no drift"). It only visits the NPC ids already in the file: it does not see new NPC ids or
transform children that gen-animations.py would add, a changed attack, defend or death pick, or a changed skeleton,
so a green run does not mean regenerating would change nothing. To fix drift, run gen-species.py and
gen-animations.py on the newer dump.
"""
import json
import re
import sys
import tarfile
import zlib

ANIMATIONS = "src/main/resources/com/oveduumnakal/gielinorgo/animations.json"
NPC_DEF = re.compile(r"(?:^|/)npc_defs/(\d+)\.json$")
SEQUENCE_DEF = re.compile(r"(?:^|/)sequences/(\d+)\.json$")
# The Maya combat sequences gen-animations.py picks by hand (its MAYA_COMBAT).
MAYA_ALLOWED = frozenset((13652, 13654))
SLOTS = ("standing", "walking", "attack", "defend", "death", "second attack")


def read_dump(path, wanted):
    """Reads the definitions of the wanted NPC ids, every sequence id, and the Maya based sequence ids."""
    defs = {}
    sequences = set()
    maya = set()
    with tarfile.open(path, mode="r:gz") as tar:
        for member in tar:
            if not member.isfile():
                continue
            match = NPC_DEF.search(member.name)
            if match:
                npc_id = int(match.group(1))
                if npc_id in wanted:
                    defs[npc_id] = json.load(tar.extractfile(member))
                continue
            match = SEQUENCE_DEF.search(member.name)
            if match:
                seq_id = int(match.group(1))
                sequences.add(seq_id)
                if json.load(tar.extractfile(member)).get("animMayaID", -1) >= 0:
                    maya.add(seq_id)
    return defs, sequences, maya


def drift(rows, defs, sequences, maya):
    """Returns one line for each way a row no longer matches the dump."""
    found = []
    for npc_id in sorted(rows):
        row = rows[npc_id]
        definition = defs.get(npc_id)
        if definition is None:
            found.append("npc %d: gone from the dump" % npc_id)
            continue
        for slot, key in ((0, "standingAnimation"), (1, "walkingAnimation")):
            now = definition.get(key, -1)
            if row[slot] != now:
                found.append("npc %d: %s sequence %d in the file, %d in the dump"
                             % (npc_id, SLOTS[slot], row[slot], now))
        for slot, seq_id in enumerate(row):
            if seq_id < 0:
                continue
            if seq_id not in sequences:
                found.append("npc %d: %s sequence %d is missing from the dump" % (npc_id, SLOTS[slot], seq_id))
            elif slot >= 2 and seq_id in maya and seq_id not in MAYA_ALLOWED:
                found.append("npc %d: %s sequence %d is Maya based now" % (npc_id, SLOTS[slot], seq_id))
    return found


def main():
    if len(sys.argv) != 2:
        raise SystemExit("usage: check-animations-drift.py dump.tar.gz")
    with open(ANIMATIONS, encoding="utf-8") as f:
        rows = {int(k): v + [-1] * (6 - len(v)) for k, v in json.load(f).items()}
    try:
        defs, sequences, maya = read_dump(sys.argv[1], set(rows))
    except (OSError, EOFError, zlib.error, tarfile.TarError, ValueError, AttributeError, KeyError) as e:
        print("could not read the dump:", e)
        sys.exit(2)
    if not defs or not sequences:
        print("the dump has no NPC definitions or sequences; wrong file?")
        sys.exit(2)
    found = drift(rows, defs, sequences, maya)
    print("npc ids checked:", len(rows), " sequences in the dump:", len(sequences))
    if found:
        print("DRIFT: %d differences. Run gen-species.py and gen-animations.py on this dump." % len(found))
        for line in found[:200]:
            print(" ", line)
        if len(found) > 200:
            print("  ... and %d more" % (len(found) - 200))
        sys.exit(1)
    print("animations.json still matches the dump.")


if __name__ == "__main__":
    main()
