# Wing client
A utility client for anarchy servers

---

## Building

To build the client, run
```
./gradlew build       # output is in build/libs
```

To launch Minecraft with the mod, run
```
./gradlew runClient
```

## Code guidelines

- **Avoid god classes**: keep classes and modules focused on a single responsibility. Split large features into smaller, cohesive pieces.
- **Use folders, but not excessively**: organize code into folders where it genuinely helps, without over-nesting or creating single-file packages.
- **Integrate cleanly with the architecture**: follow the existing patterns (modules, settings, config, keybinds, mixins) and wire new features into the established structure instead of bolting them on.