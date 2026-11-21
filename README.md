# Ignem Ad Ferrum

**Version:** 0.0.2

Minecraft mod for NeoForge 26.1.2 (Java 25). Adds ores, blocks, items, and tools with DataCraft-based catalog system.

## Dependencies

- **NeoForge** 26.1.2.128
- **MagicUtils** 1.27.4+java25 (separate mod in mods folder)

## Build

```bash
gradlew.bat build
```

## Development

- MagicUtils is included as a separate mod — place it in `run/mods/` for development.
- Creative tabs are registered via `ModCreativeModeTabs` using `DeferredRegister`.
- Block/item catalogs use DataCraft library for generation.

## Additional Resources

- Community Documentation: https://docs.neoforged.net/
- NeoForged Discord: https://discord.neoforged.net/
- MagicUtils Docs: https://magicutils.theroer.dev/docs
