# Doctor Strange Sling Ring — Minecraft Java Fabric Mod

A **true Java Fabric mod** (NOT a data pack or Bedrock add-on) that depends on **Immersive Portals** (`imm_ptl_core`).

## Features
- **Sling Ring item** (Creative -> Tools & Utilities, or craftable with 5 Gold Ingots, 1 Ender Pearl, 2 Blaze Powder).
- **Point-to-point portals (even cross-dimension!)**:
  1. Right-click to mark **Portal A**.
  2. Walk/teleport anywhere (Overworld, Nether, End) and Right-click to open **Portal B**.
  3. Look straight through the **circular see-through Immersive Portal** and walk in from **either side**!
- **Swirling orange & gold spark ring**: Dual-tone glowing dust particles + flying small flame sparks orbiting the exact circular rim every 2 ticks.
- **Easy cleanup**: `Shift + Right-click` cancels a pending anchor or closes your active portals.
- **Bonus commands**:
  - `/slingportal open <x1> <y1> <z1> <x2> <y2> <z2>`
  - `/slingportal radius <0.8..6.0>` (hold the Sling Ring to resize your circle!)
  - `/slingportal clear`
  - `/slingportal give`

---

## How to turn this source project into a `.jar` mod file

Because this is a real compiled Java mod, Gradle needs to download Minecraft, Fabric Loader, Fabric API, and Immersive Portals to compile the `.jar`.

### Option 1: Build locally on your PC (Minecraft 1.20.1 Fabric)
1. Install **Java 17 (JDK)** (e.g., Eclipse Temurin 17) and **Gradle 8.7+**.
2. Extract this zip into a folder and open a terminal inside it.
3. **Check versions in `gradle.properties`**:
   - Confirm `minecraft_version`, `loader_version`, and `fabric_api_version` at `fabricmc.net/develop/`.
   - **Recommended easiest setup for Immersive Portals**: Download the **Immersive Portals (Fabric 1.20.1)** `.jar` from Modrinth or CurseForge, create a folder named `libs/` inside this project, and drop that `.jar` into `libs/`! `build.gradle` will automatically use it instead of JitPack.
4. Run:
   ```bash
   gradle build
   ```
5. Grab your finished mod `.jar` from:
   ```
   build/libs/doctor-strange-sling-ring-1.0.0.jar
   ```
   *(Ignore the `-sources.jar` file.)*
6. Put **all 3** jars into your Minecraft `.minecraft/mods/` folder:
   - `doctor-strange-sling-ring-1.0.0.jar`
   - **Fabric API** (1.20.1)
   - **Immersive Portals** (Fabric 1.20.1)

### Option 2: Build automatically on GitHub (no Java/Gradle install needed!)
1. Create a free GitHub repository and upload the contents of this zip (including `.github/workflows/build.yml`).
2. Open the **Actions** tab on GitHub — it will automatically run `Build Fabric Mod JAR`!
3. When it finishes (green checkmark), download `doctor-strange-sling-ring-jar` from **Artifacts**.

---

## Porting note for Minecraft 1.20.4 / 1.21+
This template targets **Minecraft 1.20.1 (Fabric)** because Immersive Portals 3.x uses `portal.specialShape = createCircleShape(...)`.
If you want to build for a newer Immersive Portals version (1.20.4 / 1.21.x):
- Update `minecraft_version`, `loader_version`, `fabric_api_version`, and the Immersive Portals `.jar` in `libs/`.
- Swap `new ResourceLocation(...)` → `ResourceLocation.fromNamespaceAndPath(...)` on 1.21+.
- Swap item `getOrCreateTag()` (NBT) → Data Components on 1.20.5+.
- Check qouteall's Immersive Portals source for the `SpecialFlatPortalShape` / `PortalManipulation.makePortalRound(...)` replacement for `portal.specialShape`.
