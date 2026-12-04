"""Compares what every mixin of SkyGlass hooks into between two Minecraft versions, without starting the game.

    python -I tools/dev/mixin_audit.py <minecraft-26.2.jar> <minecraft-26.3.jar> [--store] [--dir <another mod's mixin folder>]

For each mixin (src/main/java/dev/skyglass/mixin, with src/store's own in place of the same-named ones when --store):
  - the target class must exist in the new jar,
  - every method named in method = "..." must be there with the same descriptor,
  - every @Shadow / @Accessor / @Invoker member must be there with the same descriptor,
  - and the code of each target method is compared (javap -c, constant numbers taken out).
SAME    = every target method's code is identical: the mixin applies exactly as before.
HEAD    = code differs, but the mixin only injects at HEAD/TAIL/RETURN or wraps whole methods of unchanged descriptor.
REVIEW  = code differs and the mixin reaches into it (INVOKE targets, locals, redirects): someone has to read it.
BROKEN  = a class, method or member is gone or has another descriptor.
The jars are Mojang's own, unobfuscated ones from Loom's cache; only names, descriptors and code shapes are compared.
"""
import os, re, subprocess, sys

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..'))
old_jar, new_jar = sys.argv[1], sys.argv[2]
store = '--store' in sys.argv
cache = {}


def javap(jar, cls):
    key = (jar, cls)
    if key not in cache:
        r = subprocess.run(['javap', '-p', '-s', '-c', '-cp', jar, cls], capture_output=True, text=True, encoding='utf-8', errors='replace')
        cache[key] = r.stdout if r.returncode == 0 and r.stdout.strip() else None
    return cache[key]


def members(text):
    """name -> {descriptor: normalized code}"""
    out = {}
    if text is None:
        return None
    blocks = re.split(r'\n(?=  \S)', text)
    for b in blocks:
        head = b.split('\n', 1)[0].strip()
        d = re.search(r'descriptor: (\S+)', b)
        if not d:
            continue
        m = re.search(r'([\w$<>]+)\(', head)
        if m:
            name = m.group(1)
            if name not in ('<init>', '<clinit>') and '.' in head.split('(')[0].split()[-1]:
                name = '<init>'
        else:
            m = re.search(r'([\w$]+);$', head)
            if not m:
                continue
            name = m.group(1)
        code = b.split('Code:', 1)[1] if 'Code:' in b else ''
        code = re.sub(r'#\d+', '#', code)
        code = re.sub(r'^\s*\d+: ', '', code, flags=re.M)
        code = re.sub(r'\b\d+\b', 'N', code)  # jump targets and local slots shift with any edit; the shape is what counts
        out.setdefault(name, {})[d.group(1)] = code.strip()
    return out


def imports(src):
    imp = {}
    for m in re.finditer(r'^import (?:static )?([\w.]+)\.(\w+);', src, re.M):
        imp[m.group(2)] = m.group(1) + '.' + m.group(2)
    return imp


def resolve(name, imp):
    if '.' in name and name[0].islower():
        return name
    head = name.split('.')[0]
    if head in imp:
        return (imp[head] + name[len(head):]).replace('.', '.', 1)
    return None


def binary(fqn):
    # inner classes: Outer.Inner -> Outer$Inner (a part that starts with a capital after another capital part)
    parts = fqn.split('.')
    out = []
    for p in parts:
        if out and out[-1][:1].isupper() and p[:1].isupper():
            out[-1] += '$' + p
        else:
            out.append(p)
    return '.'.join(out)


# --dir <folder>: another mod's mixin folder (SkyAttribute, SkyForge)
dirs = [sys.argv[sys.argv.index('--dir') + 1] if '--dir' in sys.argv else os.path.join(ROOT, 'src/main/java/dev/skyglass/mixin')]
files = {f: os.path.join(dirs[0], f) for f in sorted(os.listdir(dirs[0])) if f.endswith('.java')}
if store:
    sd = os.path.join(ROOT, 'src/store/java/dev/skyglass/mixin')
    if os.path.isdir(sd):
        for f in os.listdir(sd):
            files[f] = os.path.join(sd, f)

summary = {}
for f, path in sorted(files.items()):
    src = open(path, encoding='utf-8').read()
    imp = imports(src)
    problems, notes = [], []
    targets = []
    m = re.search(r'@Mixin\(\s*(?:value\s*=\s*)?\{?([^)]*?)\}?\s*(?:,[^)]*)?\)', src)
    if m:
        for t in re.findall(r'([\w.]+)\.class', m.group(1)):
            r = resolve(t, imp)
            targets.append(binary(r) if r else None)
        for t in re.findall(r'targets\s*=\s*\{?\s*"([^"]+)"', m.group(0)):
            targets.append(t.replace('/', '.'))
    if not targets or None in targets:
        summary[f] = ('REVIEW', ['target class not understood: ' + (m.group(0) if m else 'no @Mixin')], [])
        continue
    methods = set()
    for mm in re.finditer(r'method\s*=\s*(\{[^}]*\}|"[^"]*")', src):
        methods.update(re.findall(r'"([^"]+)"', mm.group(1)))
    deep = bool(re.search(r'@At\(\s*(?:value\s*=\s*)?"(?!HEAD|TAIL|RETURN)|@Local|@Redirect|@ModifyConstant|@ModifyArg|@ModifyExpressionValue|@WrapOperation|ordinal\s*=|@ModifyVariable(?![^)]*argsOnly\s*=\s*true)', src))
    shadows = []
    for sm in re.finditer(r'@Shadow[^;{]*?\s([\w$]+)\s*(\(|;|=)', src):
        shadows.append(sm.group(1))
    for am in re.finditer(r'@(Accessor|Invoker)(?:\(\s*"([^"]+)"\s*\))?[^;{]*?\s([\w$]+)\s*\(', src):
        name = am.group(2)
        if not name:
            n = am.group(3)
            n = re.sub(r'^skyglass\$', '', n)
            n = re.sub(r'^(get|set|is|invoke|call)', '', n)
            name = n[:1].lower() + n[1:]
        shadows.append(name)
    differs = False
    for t in targets:
        a, b = members(javap(old_jar, t)), members(javap(new_jar, t))
        if b is None:
            problems.append('class gone: ' + t)
            continue
        if a is None:
            notes.append('class not in the old jar: ' + t)
            a = {}
        for meth in sorted(methods):
            name = meth.split('(')[0].split(';')[-1] if '(' in meth else meth
            want = meth[meth.index('('):] if '(' in meth else None
            if name == '*':
                continue
            if name not in b:
                problems.append('method gone: %s.%s' % (t.split('.')[-1], name))
                continue
            oa, ob = a.get(name, {}), b[name]
            if want and want not in ob:
                problems.append('descriptor gone: %s.%s%s' % (t.split('.')[-1], name, want))
                continue
            if set(oa) != set(ob):
                problems.append('descriptor changed: %s.%s %s -> %s' % (t.split('.')[-1], name, sorted(oa), sorted(ob)))
                continue
            for d in ob:
                if oa.get(d) != ob[d]:
                    differs = True
                    notes.append('code differs: %s.%s' % (t.split('.')[-1], name))
        for s in sorted(set(shadows)):
            if s not in b:
                problems.append('member gone: %s.%s' % (t.split('.')[-1], s))
            elif s in a and set(a[s]) != set(b[s]):
                problems.append('member changed: %s.%s %s -> %s' % (t.split('.')[-1], s, sorted(a[s]), sorted(b[s])))
    # INVOKE / FIELD targets named in @At must still exist
    for at in re.finditer(r'target\s*=\s*"L([\w/$]+);([\w$<>]+)(\([^"]*|:[^"]*)"', src):
        owner, name, desc = at.group(1).replace('/', '.'), at.group(2), at.group(3).lstrip(':')
        ob = members(javap(new_jar, owner))
        if ob is None:
            problems.append('@At owner gone: ' + owner)
        elif name not in ob or desc not in ob[name]:
            problems.append('@At target gone: %s.%s%s' % (owner.split('.')[-1], name, desc))
    # an INVOKE named for a method must still be called inside that method in the new version
    for pm in re.finditer(r'method\s*=\s*"([\w$<>]+)[^"]*"[^;{]*?@At\([^)]*?target\s*=\s*"L([\w/$]+);([\w$<>]+)(\([^"]*)"', src, re.S):
        meth, owner, name, desc = pm.group(1), pm.group(2), pm.group(3), pm.group(4)
        for t in targets:
            b = members(javap(new_jar, t))
            if b is None or meth not in b:
                continue
            code = ' '.join(b[meth].values())
            own = t.replace('.', '/')
            hit = ('%s.%s:%s' % (owner, name, desc)) in code or (owner == own and ('Method %s:%s' % (name, desc)) in code)
            if not hit:
                problems.append('no longer called in %s: %s.%s%s' % (meth, owner.split('/')[-1], name, desc))
    status = 'BROKEN' if problems else 'SAME' if not differs else 'REVIEW' if deep else 'HEAD'
    summary[f] = (status, problems, sorted(set(notes)))

order = ['BROKEN', 'REVIEW', 'HEAD', 'SAME']
for st in order:
    names = [f for f in summary if summary[f][0] == st]
    print('\n== %s (%d)' % (st, len(names)))
    for f in names:
        _, problems, notes = summary[f]
        print('  ' + f[:-5])
        for p in problems:
            print('      ! ' + p)
        for n in notes:
            print('      - ' + n)
