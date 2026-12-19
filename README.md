# Wing client
A utility client for anarchy servers

---

## Building

To build the client, run
```
./gradlew build       # output is in build/libs
```

Each commit pushed to `main` creates a GitHub Release tagged with its commit SHA and attaches the remapped JAR. Pull requests do not publish releases.

To launch Minecraft with the mod, run
```
./gradlew runClient
```