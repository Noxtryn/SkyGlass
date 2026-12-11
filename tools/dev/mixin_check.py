"""Do the mixins of all mods in a folder apply, beside each other - without starting the game? (8.12.2026)

  python -I tools/dev/mixin_check.py [--strict] [--export=<folder>] <folder with jars, or a jar> [Minecraft version] [another jar or folder ...]

Takes the game and its libraries from this project's own build (gradlew gameClassPath -Pmc=...; the first time for a version without --offline), compiles
MixinCheck.java beside this file and runs it: Fabric's loader reads the mods as in a real start, then every class of the game that one of them changes is loaded
but not initialised. Minecraft itself never runs: no window, no sign-in, no network. What the mods write goes into an empty temporary folder. Jars ending in
.disabled are left out, as Prism does.

It finds: a mixin whose place is not there (any more), two mods that cannot change the same place, missing dependencies. With --strict also the places that may be
missing (require = 0), of every mod; after a new Minecraft version that list is worth a look. --export puts the changed classes of the game into a folder, for javap. It does not find: whether what
is drawn is right. Run only mods you would start yourself: their "preLaunch" code runs. Fabric API has to be among the jars."""
import glob, os, re, shutil, subprocess, sys, tempfile

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))


def class_path(mc):
    gradle = os.path.join(ROOT, 'gradlew.bat' if os.name == 'nt' else 'gradlew')
    run = subprocess.run([gradle, 'gameClassPath', '--offline', '-q', '-PnoPrivate', '-Pmc=' + mc], cwd=ROOT, capture_output=True, text=True, encoding='utf-8', errors='replace')
    files = [l.strip() for l in run.stdout.splitlines() if l.strip().endswith('.jar') and os.path.exists(l.strip())]
    if not files:
        sys.exit('no class path for %s:\n%s' % (mc, (run.stdout + run.stderr)[-1500:]))
    # the game and what it needs; the mods come from the folder, as in a real start
    return [f for f in files if not re.search(r'[\\/](net\.fabricmc\.fabric-api|org\.brotli)[\\/]|[\\/]remapped_mods[\\/]|[\\/]build[\\/]', f)]


def main():
    args = [a for a in sys.argv[1:] if not a.startswith('--')]
    export = ([a[9:] for a in sys.argv[1:] if a.startswith('--export=')] or [None])[0]
    if not args:
        sys.exit(__doc__)
    mc = args[1] if len(args) > 1 else '26.2'
    strict = (['-Dmixin.debug.countInjections=true'] if '--strict' in sys.argv else []) + (['-Dmixin.debug.export=true'] if export else [])
    java = os.path.join(os.environ['JAVA_HOME'], 'bin')
    work = tempfile.mkdtemp(prefix='mixin-check-')
    try:
        for d in ('mods', 'game', 'classes'):
            os.mkdir(os.path.join(work, d))
        for src in args[:1] + args[2:]:
            for j in [src] if src.endswith('.jar') else glob.glob(os.path.join(glob.escape(src), '*.jar')):
                shutil.copy(j, os.path.join(work, 'mods'))
        cp = os.pathsep.join(class_path(mc))
        subprocess.run([os.path.join(java, 'javac'), '-cp', cp, '-d', os.path.join(work, 'classes'), os.path.join(HERE, 'MixinCheck.java')], check=True)
        run = subprocess.run([os.path.join(java, 'java')] + strict + ['-Djava.awt.headless=true', '-Dfabric.modsFolder=' + os.path.join(work, 'mods'), '-cp', cp + os.pathsep + os.path.join(work, 'classes'),
                              'MixinCheck', os.path.join(work, 'game')], cwd=os.path.join(work, 'game'), capture_output=True, text=True, encoding='utf-8', errors='replace')
        if export:
            shutil.copytree(os.path.join(work, 'game', '.mixin.out', 'class'), export, dirs_exist_ok=True)
        at = run.stdout.find('=== MIXIN CHECK')
        print(run.stdout[at:].strip() if at >= 0 else '\n'.join((run.stdout + run.stderr).strip().splitlines()[-40:]) + '\n=== the loader did not get that far')
        return run.returncode if at >= 0 else 2
    finally:
        shutil.rmtree(work, ignore_errors=True)


sys.exit(main())
