# Contributing

## Build and test

```
./build-linux.sh        # or: ./gradlew build   (runs the unit tests too)
./gradlew test          # only the tests
```

The jar ends up in `build/libs`. `api-dump.txt` (made with `dump-api.sh`) lists the Minecraft methods the mixins target, so check it
when a Minecraft update breaks a hook; `/nexo doctor` and the startup hook watch tell you which hooks stopped firing.

## Keep logic testable

Code that does not need Minecraft classes (`Setting`, `ColorRule`, `Codec`, `ConfigMigrate`, `ConfigDiff`, `BundleFilter`,
`BackupRotation`, `ModPresetStore`, `AtomicIO`) lives apart from the code that does, and has tests in `src/test`. New logic of that
kind should get a test.

## Renaming a module or a setting

Never just change an id: players would lose that module's settings. Register the rename in `ConfigMigrate`
(`renameModule` / `renameSetting`) and add a test. Settings of modules a version does not know are kept in the file.

## Logging

Use `dev.hudedit.core.Log` (SLF4J), not `System.out` or `printStackTrace`.
