# Lumen Visuals (Fabric 1.21.11)

## Get the .jar (no installs needed)
1. Make a free GitHub account and create a new repository.
2. Unzip this folder. Choose "uploading an existing file" and drag in everything inside it.
3. Web uploads often skip the hidden .github folder. If so: Add file > Create new file, name it
   `.github/workflows/build.yml`, paste in the contents of `build-workflow-copy.yml`, and commit.
4. Open the Actions tab, wait for the green check, open the run and download `lumen-jar`.

To build on your own computer instead: install JDK 25 and Gradle 9.8, then run `gradle build`.
The jar lands in `build/libs/`.

## Play
Install Fabric Loader for 1.21.11, then put the Lumen jar and Fabric API (1.21.11) in your mods folder.
- Right Shift: open or close the menu
- Click a row to open its dropdown; click the switch to turn it on or off
- Press F5 to see wings, halo and trail
