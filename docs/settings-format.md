# Nexo settings export format

`/nexo settings export` writes `config/nexo-exports/<name>.nexo.json`. `/nexo settings copy` puts the same JSON on the clipboard as
`NEXO2:` + url-safe base64 of the gzipped JSON (see `Codec`). `/nexo layout export` is the older layout-only code (`NEXO1:`).

```json
{
  "format": "nexo-settings",
  "bundle": 1,
  "mod_version": "4.18.0",
  "exported": "2026-12-08T10:15:30",
  "main": { "schema": 2, "modules": { "<module id>": { "enabled": true, "<setting key>": 1 } }, "theme": {}, "locked": [], "auto": {}, "mode": 0 },
  "files": {
    "nexo_keyprofiles.json": {},
    "nexo_chatrules.json": {},
    "nexo_chattabs.json": {},
    "nexo_autoswitch.json": {},
    "nexo_modeauto.json": {},
    "nexo_modpresets.json": {}
  }
}
```

- `main` is the content of `hudedit.json`. `files` holds the small settings files that live next to it. Anything else
  (waypoints, chest memory, tags, seeds, logs, screenshots) is never exported.
- Import is split into sections (`BundleFilter.Section`): modules, theme, keys, chat, auto-switch, macros.
  Macros are only imported when asked for, because they send chat lines and commands.
- A code made with `/nexo settings copy` is a "share" bundle: `main.auto` and the two auto-switch files are left out because they list the servers you play on.
- Before every import the current setup is saved as `before-last-import`.
- Unknown modules in `main.modules` are kept in the config file so a newer export never loses data (see `ConfigMigrate`).
