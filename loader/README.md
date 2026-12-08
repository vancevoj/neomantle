# Neo Mantle loader

The jar players download as Neo Mantle. It is a small FML 4 service layer jar with the normal Neo Mantle mod jar
nested inside, byte for byte. It fixes Neo Tinkers' issue [#40](https://github.com/vancevoj/neotinkers/issues/40): mods built
against Slime Knights' official Mantle (Ceramics and alike) crashed next to Neo Mantle with
`NoClassDefFoundError: slimeknights/mantle/...`.

## What it does

Neo Mantle and official Mantle are both the mod `mantle` in the package `slimeknights.mantle`, so NeoForge keeps only
the higher version (Neo Mantle) and every mod that needs official Mantle crashes. At startup the loader
(`neomantle.loader.LoaderLocator`, a candidate locator) does two things:

1. It adds the nested Neo Mantle mod jar, always. Without official Mantle in the mods folder that is all it does, and
   the game starts exactly as with the plain Neo Mantle jar.
2. When official Mantle is in the mods folder, it rewrites official Mantle and every mod that depends on it to
   `mantle_official` (package `slimeknights.mantle_official`, mod id and namespace `mantle_official`; class files
   through the constant pool only), caches the result in `.cache/neomantle/official-mantle/<hash>/` and adds the
   rewritten jars in place of the originals, which are marked located so NeoForge skips them. Both Mantles then load
   side by side. Neo Mantle, Neo Tinkers' and Tinkers addons are never touched and keep using Neo Mantle.

A mod counts as using official Mantle when its `neoforge.mods.toml` names `mantle` as a dependency, it does not require
`tconstruct`, and the version range it asks for accepts the installed official Mantle (a mod built for Neo Mantle asks
for a Neo Mantle version).

If anything goes wrong the loader never stops the game: official Mantle is left to NeoForge with a warning (the old
behaviour), and a mod that cannot be rewritten is left out with a warning instead of crashing next to Neo Mantle.

## Turning it off

Either of these leaves official Mantle to NeoForge (NeoForge then keeps only Neo Mantle, as before):

- `official_mantle = false` in `config/neomantle-loader.toml`. The loader only reads this file and never creates it;
  without it the step is on.
- the launch flag `-Dneomantle.officialMantle=false`.

## Next to the Neo Tinkers' experimental build

The experimental Neo Tinkers' jar has its own copy of this step. Only one of them acts per launch: the loader runs
first (priority 600, the Neo Tinkers' shell has 500) and marks official Mantle located, so the shell finds nothing to
do and never adds a second `mantle_official`. Had the shell run first, it would not have found Neo Mantle in the mods
folder (this jar is a service layer jar, which FML marks located) and would have skipped, leaving the step to the
loader. Its own `official_mantle` setting in `config/neotinkers-bridge.toml` therefore has no effect next to this jar;
use `config/neomantle-loader.toml`.

The loader shares no package with the Neo Tinkers' shell (`neomantle.loader`, `neomantle.loader.toml`), because both
jars sit in FML's service layer, where a split package breaks the boot.

## Limits

- Worlds that had official Mantle content before lose it: its IDs are now `mantle_official:`, not `mantle:`.
- Mods that bundle official Mantle as jar-in-jar, or that use it without declaring the dependency in their
  `neoforge.mods.toml`, are not detected and still crash.

## Building

Java 21 (Gradle 8.10 does not run on Java 25):

```
cd loader
JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./gradlew loaderJar \
    -PmodJar=../build/libs/NeoMantle-1.21.1-1.21.0-vNN.jar -PloaderOut=/path/NeoMantle-1.21.1-1.21.0-vNN.jar
```

`-PmodJar` is the plain mod jar from `./gradlew build` at the repository root. Without `-PloaderOut` the jar goes to
`loader/build/loader/`. The task refuses anything that is not the Neo Mantle mod jar (or is already a loader jar).
The outer jar has the mod's manifest attributes plus `Automatic-Module-Name: neomantle.loader`, a copy of the mod's
`META-INF/neoforge.mods.toml` and logo (launchers read those), the loader classes and their services entry, and the
mod jar stored at `META-INF/neomantle/mod/<name>`, checked byte identical by SHA-256. Entries have fixed timestamps
and a fixed order, so the same mod jar always gives the same loader jar.

Tests: `./gradlew test`; add `-PofficialMantleJars=DIR` to also rewrite real jars in DIR (official Mantle, Ceramics)
and check every class.
