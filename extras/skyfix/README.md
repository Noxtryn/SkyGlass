# SkyGlass Sky Fix 1.0.1

A tiny client mod for Minecraft 26.2 and 26.3 that stops a crash of **Skyboxify 3.6.1**:
`NullPointerException` in `LevelRenderer...skyboxify$renderSkyboxes`, in the first frame after a world or server change.

**Cause:** Minecraft extracts the sky state only while its sky renderer exists. Skyboxify writes its data during that extraction.
After a world change the sky renderer is built anew inside the sky pass, so in that frame Skyboxify's data is missing and it crashes.

**Fix:** right before the sky pass is built and again right before the sky is drawn, missing data is filled in the same way Skyboxify does it,
through reflection. Without Skyboxify it does nothing; on any error it switches itself off. The first time it steps in it logs
`[SkyGlass Sky Fix] filled in missing Skyboxify sky data`.

One jar for 26.2 and 26.3. Built with `javac --release 21` against the client jar and sponge-mixin (`src/`, `res/`).
Independent of the SkyGlass mod.
