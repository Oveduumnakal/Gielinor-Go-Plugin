"""Which controls each method of the plugin reads, so the lab can list only those that matter to a scene.

Every method of the copy that reads one is given a call that notes it ran. The controls a scene uses are then the ones
read by the methods that ran while it was drawn, directly or through a static field. Line numbers are never changed.
"""
import re

import literals

# The lab's scenes read some of the plugin's values themselves, so they are followed too; the rest of the lab is not.
# Methods the lab itself adds to each copied class. They touch every value, so they would make everything look used.
LAB_METHODS = {"labSet", "labColor", "labRecompute", "labClear"}
NOT_FOLLOWED = re.compile(r"^(LabLit_\w+|Lab(Registry|Server|Seen|Elements|Boxes|Theme|Data|Portraits))$")
CHAIN = re.compile(r"(?<![\w.])(?:[A-Za-z_]\w*\.)*[A-Za-z_]\w*")
ANNOTATION = re.compile(r"@\w+(\s*\((?:[^()]|\([^()]*\))*\))?")
TYPE = re.compile(r"\b(class|interface|enum)\s+([A-Za-z_]\w*)")
CONTROL_FLOW = re.compile(r"^(else\s+)?(if|for|while|switch|synchronized|catch)\b")
ANONYMOUS = re.compile(r"\bnew\s+[\w.<>\[\], ?]+\(.*\)$", re.S)
METHOD_END = re.compile(r"\)\s*(throws\s+[\w.,\s]+)?$")
FIELD_NAME = re.compile(r"([A-Za-z_]\w*)\s*(\[\s*\])?\s*$")


def masked(text):
    """The source with strings, characters and comments blanked out, so positions still match."""
    out, in_comment = [], False
    for line in text.split("\n"):
        code, in_comment = literals.code_mask(line, in_comment)
        out.append(code)
    return "\n".join(out)


def outline(code):
    """Splits one masked source into methods, static fields and everything else at class level.

    Returns the methods as (name, start, end) of their bodies, the static fields as (name, start, end) of their
    declarations, the rest as (start, end) spans, and the names of the classes declared.
    """
    methods, fields, rest, types = [], [], [], []
    stack, start = [], 0
    for at, c in enumerate(code):
        top = stack[-1] if stack else None
        in_field = any(frame["kind"] == "init" for frame in stack)
        if c == "{":
            header = ANNOTATION.sub("", code[start:at]).strip()
            frame = {"kind": "block", "open": at}
            declared = TYPE.search(header)
            if in_field:
                frame["kind"] = "inner"
            elif top is None or top["kind"] == "type":
                if declared and "=" not in header:
                    frame.update(kind="type", keyword=declared.group(1))
                    types.append(declared.group(2))
                elif "=" in header:
                    frame["kind"] = "init"
                elif METHOD_END.search(header):
                    frame.update(kind="method", name=header.split("(")[0].split()[-1])
                elif top and top["keyword"] == "enum":
                    frame.update(kind="type", keyword="class")
            elif declared and "=" not in header:
                frame.update(kind="type", keyword=declared.group(1))
                types.append(declared.group(2))
            elif ANONYMOUS.search(header) and not CONTROL_FLOW.match(header):
                frame.update(kind="type", keyword="class")
            stack.append(frame)
            if frame["kind"] not in ("init", "inner") and not in_field:
                start = at + 1
        elif c == "}" and stack:
            frame = stack.pop()
            if frame["kind"] == "method":
                methods.append((frame["name"], frame["open"] + 1, at))
            if frame["kind"] not in ("init", "inner") and not any(f["kind"] == "init" for f in stack):
                start = at + 1
        elif c == ";" and not in_field:
            if top and top["kind"] == "type":
                statement = ANNOTATION.sub("", code[start:at])
                head = statement.split("=")[0]
                static = re.search(r"\bstatic\b", head) or top["keyword"] == "interface"
                name = FIELD_NAME.search(head) if "=" in statement else None
                if static and name:
                    fields.append((name.group(1), start, at))
                else:
                    rest.append((start, at))
            start = at + 1
    return methods, fields, rest, types


def instrument(source, declarations, written):
    """Adds the noting calls to the copied sources, the lab's scenes among them.

    Returns, for each noting call's number, the IDs of the controls its method reads.
    """
    named = {(e["file"], (e["nested"] + "." if e["nested"] else "") + e["name"]): e["id"] for e in declarations}
    inline = {(e["holder"], e["key"]): e["id"] for e in written}
    parsed, statics, anywhere, nested = {}, {}, {}, {}
    for path in sorted(source.glob("*.java")):
        if NOT_FOLLOWED.match(path.stem):
            continue
        text = path.read_text(encoding="utf-8")
        code = masked(text)
        methods, fields, rest, types = outline(code)
        parsed[path.stem] = (path, text, code, methods, fields, rest)
        for name, start, end in fields:
            statics.setdefault((path.stem, name), []).append(code[start:end].split("=", 1)[1])
            anywhere.setdefault(name, set()).add(path.stem)
        for name in types:
            nested.setdefault(name, set()).add(path.stem)
    controls = {}
    for (stem, full), ident in named.items():
        controls.setdefault((stem, full.split(".")[-1]), set()).add(ident)
        anywhere.setdefault(full.split(".")[-1], set()).add(stem)

    memo = {}

    def owners(stem, qualifier, name):
        """The files whose static field a name could mean."""
        files = anywhere[name]
        if qualifier is None:
            return {stem} if stem in files else files if len(files) == 1 else set()
        if qualifier in parsed:
            return files & {qualifier}
        return files & nested.get(qualifier, set())

    def field(key):
        if key not in memo:
            memo[key] = set(controls.get(key, ()))
            for expression in statics.get(key, ()):
                memo[key] |= reads(key[0], expression)
        return memo[key]

    def reads(stem, code):
        found = set()
        for match in CHAIN.finditer(code):
            parts = match.group(0).split(".")
            if parts[0].startswith("LabLit_") and len(parts) > 1:
                ident = inline.get((parts[0], parts[1]))
                if ident:
                    found.add(ident)
                continue
            for i, part in enumerate(parts):
                if part in anywhere:
                    for owner in owners(stem, parts[i - 1] if i else None, part):
                        found |= field((owner, part))
                    break
        return found

    usage = []
    for stem, (path, text, code, methods, fields, rest) in parsed.items():
        always = set()
        for start, end in rest:
            always |= reads(stem, code[start:end])
        noted = []
        for name, start, end in methods:
            if name in LAB_METHODS:
                continue
            found = reads(stem, code[start:end])
            # Nothing may come before this(...) or super(...), so such a constructor counts for its whole file.
            if re.match(r"\s*(this|super)\s*\(", code[start:end]):
                always |= found
                continue
            noted.append((start, found))
        # A file's class level values count whenever any of its methods runs, so each one must note that it ran.
        noted = [(start, found | always) for start, found in noted]
        calls = []
        for start, found in sorted(noted):
            if found:
                calls.append((start, " LabSeen.method(%d);" % len(usage)))
                usage.append(sorted(found))
        for start, call in reversed(calls):
            text = text[:start] + call + text[start:]
        if calls:
            path.write_text(text, encoding="utf-8", newline="\n")
    return usage
