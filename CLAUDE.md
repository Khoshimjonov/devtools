# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

DevTools is a Java 17 desktop application that runs as a system tray tool providing:
- **Text formatter**: detects and formats JSON, XML, SQL, and Java code via a global hotkey (default: `Alt+Shift+F`)
- **Port manager**: shows active developer ports in a popup when the tray icon is left-clicked

## Build Commands

```bash
# Compile and package the fat JAR (skips tests)
mvn clean package -DskipTests

# Run directly from the fat JAR after building
java -jar target/DevTools.jar

# Production build (Windows — creates native .exe via jpackage + jlink)
./build.bat

# Production build (Linux/Mac — creates native binary)
./build.sh
```

The build scripts produce output under `build/release/`:
- `windows/` or `linux/` — native bundled app (no JRE required by end user)
- `windows-debug/` or `linux-debug/` — same but with a console window and `-Dapp.debug=true`
- `cross-platform/` — plain JAR + launcher scripts (requires Java 17+ on target machine)

There are no automated tests in this project.

## Architecture

### Entry Point & Lifecycle
`DevToolsApp` (singleton via `getInstance()`) owns the three top-level components and wires them together:
1. `AppConfig.load()` — reads/writes `~/.devtools/config.json` (Gson)
2. `TrayManager.init()` — registers the system tray icon and context menu
3. `GlobalHotkeyManager.start()` — registers a system-wide native key hook (JNativeHook)

`DevToolsApp.restart()` is called after settings changes to reload locale, rebuild the tray, and re-register the hotkey.

### Hotkey → Formatter Flow
When the hotkey fires, `GlobalHotkeyManager` simulates `Ctrl+C` via `java.awt.Robot` to capture selected text, then opens `FormatterWindow` on the Swing EDT. `FormatterWindow` auto-detects the format type (JSON/XML/SQL/Java) using regex heuristics in `detectFormatType()` and delegates formatting to the matching `TextFormatter` implementation. The user can manually switch format types via buttons in the window title bar.

### UI Components
- `TrayManager` — system tray icon + left-click popup (`PortsPopupWindow`) + right-click menu
- `PortsPopupWindow` — lists active ports (runs OS commands to detect developer ports)
- `FormatterWindow` — undecorated, always-on-top `JFrame` with RSyntaxTextArea; closes on focus loss or Escape
- `SettingsDialog` — configures language, hotkey, and autostart; opened from the tray context menu

### Formatters (`uz.khoshimjonov.devtools.formatter`)
All implement `TextFormatter.format(String): String`:
- `JsonFormatter` — Gson pretty-print
- `XmlFormatter` — DOM + Transformer indent
- `SqlFormatter` — manual keyword-based formatter
- `JavaDtoFormatter` — parses Java `toString()` / builder-style output into readable form

### i18n
`Messages` loads `.properties` files from the classpath (`messages_en.properties`, `messages_ru.properties`, `messages_uz.properties`). Call `Messages.get("key")` everywhere UI strings are needed. Changing language calls `Messages.setLocale(lang)` then `DevToolsApp.getInstance().restart()`.

### Config & Autostart
`AppConfig` is a plain POJO persisted as JSON in `~/.devtools/config.json`. The `autostart` field is kept in sync with `AutoStartManager`, which uses platform-native mechanisms:
- **Windows**: `HKCU\Software\Microsoft\Windows\CurrentVersion\Run` registry key
- **Linux**: `~/.config/autostart/<app>.desktop` file
- **Mac**: `~/Library/LaunchAgents/com.devtools.plist` + `launchctl`

Autostart cannot be enabled when running from an IDE (`AutoStartManager.isRunningFromIDE()` returns `true` in that case).

### Key Dependencies
| Library | Purpose |
|---|---|
| `jnativehook 2.2.2` | Global keyboard hook (cross-platform native) |
| `flatlaf 3.2.5` | FlatDarkLaf look and feel |
| `rsyntaxtextarea 3.6.1` | Syntax-highlighted editor in FormatterWindow |
| `gson 2.10.1` | JSON config serialization |

The fat JAR is produced by `maven-shade-plugin` and output to `target/DevTools.jar`.
