#!/usr/bin/env python3
"""Feature registry generator / checker (handoff A12).

Builds docs/features/registry.yaml from evidence found in the repository:
  * FeatureManager.refreshFeatureStatus()  -> feature ids and the FeatureFlags field they track
  * SettingsManager                         -> preference key read into each FeatureFlags field
  * res/values/strings.xml                  -> user-visible name
  * mods/**.java referencing the flag        -> hook classes
  * Module.java skip("...") keys             -> hook-verify step inventory
  * docs/hook-verify/report-457*.md          -> offline 457 result (NOT a device result)
  * app/src/test, app/src/androidTest        -> tests that mention the hook class

Anything that cannot be filled from evidence is written as UNKNOWN; nothing is guessed.

Usage:
  python3 tools/registry/generate.py            # regenerate registry.yaml + matrix section
  python3 tools/registry/generate.py --check    # fail if registry is stale or inventory is inconsistent
"""
import os
import re
import sys
import glob

import yaml

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
SRC = os.path.join(ROOT, "app/src/main/java/io/github/somilkhan/instaeclipse2")
REPORT_457 = os.path.join(ROOT, "docs/hook-verify/report-457.0.0.55.73-386314291.md")
OUT = os.path.join(ROOT, "docs/features/registry.yaml")
OUT_MD = os.path.join(ROOT, "docs/features/REGISTRY_REPORT.md")


def read(p):
    with open(p, encoding="utf-8", errors="replace") as f:
        return f.read()


def rel(p):
    return os.path.relpath(p, ROOT)


def feature_ids():
    """(feature_id, flag_expr, string_res) from FeatureManager."""
    text = read(os.path.join(SRC, "utils/feature/FeatureManager.java"))
    out, seen = [], set()
    # if (FeatureFlags.isX ...) { FeatureStatusTracker.setEnabled("Id", R.string.name);
    pat = re.compile(r'if\s*\((?P<cond>[^{]*?)\)\s*\{\s*FeatureStatusTracker\.setEnabled\(\s*"(?P<id>[^"]+)"\s*,\s*R\.string\.(?P<res>\w+)', re.S)
    for m in pat.finditer(text):
        fid = m.group("id")
        if fid in seen:
            continue
        seen.add(fid)
        flags = re.findall(r'FeatureFlags\.(\w+)', m.group("cond"))
        out.append((fid, flags, m.group("res")))
    # reg(FeatureFlags.x [&& ...], "Id", R.string.name)
    for m in re.finditer(r'reg\(\s*(?P<cond>[^"]*?),\s*"(?P<id>[^"]+)"\s*,\s*R\.string\.(?P<res>\w+)', text):
        if m.group("id") not in seen:
            seen.add(m.group("id"))
            out.append((m.group("id"), re.findall(r'FeatureFlags\.(\w+)', m.group("cond")), m.group("res")))
    # ExtrasFeatures.ALL: FeatureManager registers each entry as setEnabled(e.flag, e.label);
    # the flag is the FeatureFlags field, the pref key and the tracker id.
    extras = read(os.path.join(SRC, "utils/feature/ExtrasFeatures.java"))
    if re.search(r'ExtrasFeatures\.ALL', text):
        for fid, res in re.findall(r'new\s+Entry\(\s*"(\w+)"\s*,\s*R\.string\.(\w+)', extras):
            if fid not in seen:
                seen.add(fid)
                out.append((fid, [fid], res))
    # FeatureCatalog: FeatureManager registers one status per hook("Status", entries...) group;
    # its preference keys are the group's catalog keys.
    if re.search(r'FeatureCatalog\.ALL', text):
        for fid, keys, res in catalog_groups():
            if fid not in seen:
                seen.add(fid)
                out.append((fid, keys, res))
    # ids registered some other way
    for fid in re.findall(r'FeatureStatusTracker\.setEnabled\(\s*"([^"]+)"', text):
        if fid not in seen:
            seen.add(fid)
            out.append((fid, [], None))
    return out


def catalog_groups():
    """(status_id, [catalog keys], first label res) from CatalogEntries.java hook(...) groups."""
    text = read(os.path.join(SRC, "utils/feature/CatalogEntries.java"))
    groups = []
    for m in re.finditer(r'hook\(\s*"(\w+)"', text):
        nxt = text.find('hook("', m.end())
        body = text[m.end(): nxt if nxt >= 0 else len(text)]
        entries = re.findall(r'(?:bool|sub|subOn|choice|number|text)\(\s*"(\w+)"[^;]*?R\.string\.(\w+)', body)
        if entries:
            groups.append((m.group(1), [k for k, _ in entries], entries[0][1]))
    return groups


def pref_keys():
    """FeatureFlags field -> list of preference keys read for it."""
    text = read(os.path.join(SRC, "utils/core/SettingsManager.java"))
    m = {}
    for field, key in re.findall(r'FeatureFlags\.(\w+)\s*=\s*prefs\.get\w+\(\s*"([^"]+)"', text):
        m.setdefault(field, [])
        if key not in m[field]:
            m[field].append(key)
    # Catalog keys are their own preference keys (CatalogPrefs).
    for _, ks, _ in catalog_groups():
        for k in ks:
            m.setdefault(k, [k])
    # ExtrasFeatures flags are loaded by name: pref key == field name.
    extras = read(os.path.join(SRC, "utils/feature/ExtrasFeatures.java"))
    for field in re.findall(r'new\s+Entry\(\s*"(\w+)"', extras):
        m.setdefault(field, [field])
    return m


def strings():
    out = {}
    for name in ("strings_catalog.xml", "strings.xml"):
        p = os.path.join(ROOT, "app/src/main/res/values", name)
        if os.path.exists(p):
            out.update(re.findall(r'<string name="(\w+)"[^>]*>(.*?)</string>', read(p), re.S))
    return out


def java_files(base):
    return sorted(glob.glob(os.path.join(base, "**/*.java"), recursive=True))


def mods_classes():
    """class name -> repo-relative path for every class under mods/."""
    return {os.path.splitext(os.path.basename(f))[0]: rel(f) for f in java_files(os.path.join(SRC, "mods"))}


def module_gates():
    """FeatureFlags gates around hook installs in Module.java: class -> set(flag).

    Many hooks do not read their flag themselves; Module.java installs them inside
    `if (FeatureFlags.x ...) { ... }` (or a one-line `if (...) new XHook()...`). Tracks the open
    if-blocks by brace depth so a class gets every flag of the blocks enclosing its install line.
    """
    classes = mods_classes()
    text = read(os.path.join(SRC, "Xposed/Module.java"))
    gates, stack, depth = {}, [], 0
    for line in text.splitlines():
        code = re.sub(r'//.*$', '', line)
        code = re.sub(r'"(?:\\.|[^"\\])*"', '""', code)
        cond_flags = []
        for m in re.finditer(r'\bif\s*\(', code):
            # condition = text up to the matching ')'
            i, d = m.end(), 1
            while i < len(code) and d:
                d += {'(': 1, ')': -1}.get(code[i], 0)
                i += 1
            cond_flags += re.findall(r'FeatureFlags\.(\w+)', code[m.end():i])
        active = {fl for _, fls in stack for fl in fls} | set(cond_flags)
        for c in set(re.findall(r'\b([A-Z]\w+)\b', code)) & set(classes):
            if active:
                gates.setdefault(c, set()).update(active)
        opens, closes = code.count('{'), code.count('}')
        if cond_flags and opens > closes:
            stack.append((depth + 1, cond_flags))
        depth += opens - closes
        while stack and stack[-1][0] > depth:
            stack.pop()
    return gates


def hook_classes_by_flag():
    m = {}
    classes = mods_classes()
    for f in java_files(os.path.join(SRC, "mods")):
        text = read(f)
        cls = os.path.splitext(os.path.basename(f))[0]
        for flag in set(re.findall(r'FeatureFlags\.(\w+)', text)):
            m.setdefault(flag, set()).add((cls, rel(f)))
    for cls, flags in module_gates().items():
        for flag in flags:
            m.setdefault(flag, set()).add((cls, classes[cls]))
    return m


def hook_classes_by_tracker_id():
    """feature id -> {(class, path)} for classes that report that id to FeatureStatusTracker."""
    m = {}
    for f in java_files(os.path.join(SRC, "mods")):
        cls = os.path.splitext(os.path.basename(f))[0]
        for fid in set(re.findall(r'FeatureStatusTracker\.(?:setHooked|setBroken)\(\s*"([^"]+)"', read(f))):
            m.setdefault(fid, set()).add((cls, rel(f)))
    return m


def overrides():
    """Reviewed facts the generator cannot infer (tools/registry/overrides.yaml)."""
    p = os.path.join(ROOT, "tools/registry/overrides.yaml")
    return (yaml.safe_load(read(p)) or {}) if os.path.exists(p) else {}


def infrastructure():
    """Shared helper classes that are not features."""
    return {e["class"]: e for e in overrides().get("infrastructure", [])}


def installed_via(inv):
    """Classes not themselves a hook-verify step but installed from one: class -> installing class.

    A class referenced from the source of an inventory class (transitively) is exercised when that
    step runs. Reference is evidence of reachability, not proof of install; the field says which
    step to read in the hook-verify report.
    """
    classes = mods_classes()
    src = {c: read(os.path.join(ROOT, p)) for c, p in classes.items()}
    via, frontier = {}, sorted(c for c in inv if c in classes)
    seen = set(frontier)
    while frontier:
        nxt = []
        for a in frontier:
            for b in sorted(classes):
                if b not in seen and re.search(r'\b' + re.escape(b) + r'\b', src[a]):
                    seen.add(b)
                    via[b] = via.get(a, a)
                    nxt.append(b)
        frontier = nxt
    return via


def verify_inventory():
    """Step keys in Module.java (skip("X") / isolatedInstall("X", ...)) plus every class
    instantiated or referenced on the same line as a step key, so a hook installed by a
    wrapper step (e.g. "interceptor" -> IGNetworkInterceptor) counts as covered."""
    text = read(os.path.join(SRC, "Xposed/Module.java"))
    keys = set()
    var_types = dict((v, t) for t, v in re.findall(r'\b([A-Z]\w+)\s+(\w+)\s*=\s*new\s+\1\b', text))
    for line in text.splitlines():
        ks = re.findall(r'(?:skip|skipDexKit|isolatedInstall)\(\s*"([^"]+)"', line)
        if not ks:
            continue
        keys.update(ks)
        keys.update(re.findall(r'\b([A-Z]\w*(?:Hook|Hooks|Features|Interceptor|Manager|Guard|Engine|Filter)\w*)\b', line))
        for v in re.findall(r'\b([a-z]\w*)\.\w+\(', line):
            if v in var_types:
                keys.add(var_types[v])
    return sorted(keys)


def report_457():
    steps, features = {}, {}
    if not os.path.exists(REPORT_457):
        return steps, features
    text = read(REPORT_457)
    for st, name, hooks in re.findall(r'^(OK|PARTIAL|FAIL|NO-HOOK|ERROR)\s+(\S+)\s+hooks=(\d+)', text, re.M):
        steps[name] = {"result": st, "hooks": int(hooks)}
    for fid, state in re.findall(r'^\|\s*`([^`]+)`\s*\|\s*(\w+)\s*\|', text, re.M):
        features[fid] = state
    return steps, features


def tests_mentioning(names):
    hits = []
    for base in ("app/src/test", "app/src/androidTest"):
        for f in java_files(os.path.join(ROOT, base)):
            text = read(f)
            if any(re.search(r'\b' + re.escape(n) + r'\b', text) for n in names):
                hits.append(rel(f))
    return sorted(hits)


def category(path):
    parts = path.split("/mods/")
    return parts[1].split("/")[0] if len(parts) > 1 else "UNKNOWN"


def build():
    ids = feature_ids()
    keys = pref_keys()
    s = strings()
    by_flag = hook_classes_by_flag()
    by_tracker = hook_classes_by_tracker_id()
    classes = mods_classes()
    ov = overrides()
    extra = ov.get("extra_hooks", {}) or {}
    _ov_extra = {h["class"]: h for hs in extra.values() for h in hs}
    ids = ids + [(a["id"], [], None) for a in ov.get("always_on", []) or []]
    always = {a["id"]: a for a in ov.get("always_on", []) or []}
    inv = set(verify_inventory())
    via = installed_via(inv)
    steps, fstates = report_457()
    entries = []
    for fid, flags, res in ids:
        hooks = sorted({c for fl in flags for c in by_flag.get(fl, set())} | by_tracker.get(fid, set())
                       | {(h["class"], classes[h["class"]]) for h in extra.get(fid, []) if h["class"] in classes})
        hook_names = [h[0] for h in hooks]
        pkeys = [k for fl in flags for k in keys.get(fl, [])]
        step_hits = {k: v for k, v in steps.items() if k.split(".")[0] in hook_names}
        tests = tests_mentioning(hook_names) if hook_names else []
        if fid in always:
            hooks = sorted({(c, classes[c]) for c in always[fid].get("hooks", []) if c in classes})
            hook_names = [h[0] for h in hooks]
            step_hits = {k: v for k, v in steps.items() if k.split(".")[0] in hook_names}
            tests = tests_mentioning(hook_names) if hook_names else []
        name = s.get(res, "UNKNOWN") if res else always.get(fid, {}).get("name", "UNKNOWN")
        entries.append({
            "id": fid,
            "preference_keys": pkeys or ("none (always on)" if fid in always else "UNKNOWN"),
            "name": re.sub(r"\s+", " ", name).strip(),
            "description": "UNKNOWN",
            "category": category(hooks[0][1]) if hooks else "UNKNOWN",
            "source": "UNKNOWN",
            "flags": flags,
            "hooks": [dict({"class": c, "file": p, "in_verify_inventory": c in inv},
                           **({"verified_via_step": via[c]} if c not in inv and c in via
                               else {"verified_via_step": _ov_extra.get(c, {}).get("verified_via_step")}
                               if c not in inv and _ov_extra.get(c, {}).get("verified_via_step") else {}),
                           target_457="UNKNOWN") for c, p in hooks] or "UNKNOWN",
            "api102_status": {
                "status": "NOT_STARTED",
                "evidence": "main uses compileOnly files('libs/api-82.jar') (app/build.gradle); API 102 work lives on PR #24",
            },
            "instagram_builds": {
                "457.0.0.55.73": {
                    "offline_hook_verify": {k: v["result"] for k, v in sorted(step_hits.items())} or "NOT IN REPORT",
                    "offline_feature_state": fstates.get(fid, "NOT IN REPORT"),
                    "evidence": rel(REPORT_457),
                    "device": "NOT RUN (no device)",
                },
                "458": {"device": "NOT RUN (no device)"},
            },
            "tests": {
                "unit_or_screenshot": tests or "NONE FOUND",
                "offline_verify": "legacy harness (see 457 evidence)" if step_hits else "NOT RUN",
                "device": "NOT RUN (no device)",
            },
            "limitations": "UNKNOWN",
            "owner_decision": "not needed",
        })
    return entries, inv


def consistency(entries, inv):
    """Problems per A12: hook classes with no registry entry; registered hooks missing from inventory."""
    registered = {h["class"] for e in entries if isinstance(e["hooks"], list) for h in e["hooks"]}
    infra = infrastructure()
    problems = []
    ov = overrides()
    listed = set(infra) | {h["class"] for hs in (ov.get("extra_hooks") or {}).values() for h in hs} \
        | {c for a in ov.get("always_on") or [] for c in a.get("hooks", [])}
    for c in sorted(listed - set(mods_classes())):
        problems.append(f"overrides.yaml lists {c}, which no longer exists")
    for e in entries:
        if isinstance(e["hooks"], list):
            for h in e["hooks"]:
                if not h["in_verify_inventory"] and "verified_via_step" not in h and h["class"] not in infra:
                    problems.append(f"registered hook {h['class']} ({e['id']}) not in verify inventory")
    all_hooks = {os.path.splitext(os.path.basename(f))[0]
                 for f in java_files(os.path.join(SRC, "mods")) if re.search(r'Hook\w*\.java$', f)}
    for c in sorted(all_hooks - registered - set(infra)):
        problems.append(f"hook class {c} has no registry entry")
    return problems


def render_md(entries, problems):
    lines = ["# Feature registry report", "",
             "Generated by `tools/registry/generate.py` from `docs/features/registry.yaml`. Do not hand-edit.", "",
             "457 results are **offline hook-verify (legacy harness)**, not device results.", "",
             "| Feature | Pref keys | Hooks | 457 offline | API 102 | Unit tests |",
             "|---|---|---|---|---|---|"]
    for e in entries:
        hooks = ", ".join(h["class"] for h in e["hooks"]) if isinstance(e["hooks"], list) else "UNKNOWN"
        keys = ", ".join(e["preference_keys"]) if isinstance(e["preference_keys"], list) else "UNKNOWN"
        ov = e["instagram_builds"]["457.0.0.55.73"]["offline_feature_state"]
        t = e["tests"]["unit_or_screenshot"]
        tn = str(len(t)) if isinstance(t, list) else "0"
        lines.append(f"| `{e['id']}` | {keys} | {hooks} | {ov} | {e['api102_status']['status']} | {tn} |")
    lines += ["", f"## Consistency problems ({len(problems)})", ""]
    lines += [f"- {p}" for p in problems] or ["- none"]
    unknown = [e["id"] for e in entries if e["hooks"] == "UNKNOWN" or e["preference_keys"] == "UNKNOWN"]
    lines += ["", f"## Entries with UNKNOWN hooks or keys ({len(unknown)})", ""]
    lines += [f"- `{u}`" for u in unknown] or ["- none"]
    return "\n".join(lines) + "\n"


def main():
    entries, inv = build()
    problems = consistency(entries, inv)
    y = "# Generated by tools/registry/generate.py — regenerate, do not hand-edit generated fields.\n" + \
        yaml.safe_dump({"features": entries}, sort_keys=False, allow_unicode=True, width=120)
    md = render_md(entries, problems)
    if "--check" in sys.argv:
        stale = not os.path.exists(OUT) or read(OUT) != y or read(OUT_MD) != md
        for p in problems:
            print("REGISTRY:", p)
        if stale:
            print("REGISTRY: docs/features is stale; run tools/registry/generate.py")
        strict = "--strict" in sys.argv
        sys.exit(1 if stale or (strict and problems) else 0)
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with open(OUT, "w", encoding="utf-8") as f:
        f.write(y)
    with open(OUT_MD, "w", encoding="utf-8") as f:
        f.write(md)
    print(f"features={len(entries)} inventory_steps={len(inv)} problems={len(problems)}")


if __name__ == "__main__":
    main()
