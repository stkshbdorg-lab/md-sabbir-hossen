#!/bin/bash
# JVM logic + save/migration tests. No Android device needed:
# SaveManager runs against a stub Context and the real org.json jar.
set -e
cd "$(dirname "$0")/../.."
export JAVA_HOME="${JAVA_HOME:-$HOME/workspace/jdk/jdk-17.0.21.1+2}"
export PATH="$JAVA_HOME/bin:$PATH"
export JAVA_OPTS="${JAVA_OPTS:--Xmx3072m}" # কোড বড়: heap ছাড়া kotlinc OOM
# Prefer the bundled kotlinc; fall back to one on PATH (source-zip users).
KOTLINC="tools/k19/kotlinc/bin/kotlinc"
[ -x "$KOTLINC" ] || KOTLINC="$(command -v kotlinc)"
STDLIB="tools/k19/kotlinc/lib/kotlin-stdlib.jar"
[ -f "$STDLIB" ] || STDLIB="$(dirname "$(dirname "$KOTLINC")")/lib/kotlin-stdlib.jar"
OUT="$(mktemp -d)"
trap 'rm -rf "$OUT"' EXIT
OPENBLAS_NUM_THREADS=1 python3 tools/village_assets.py
python3 tools/test/ReleaseResourcesTest.py
"$KOTLINC" -classpath tools/test/lib/json.jar -jvm-target 17 -d "$OUT/classes" \
  app/src/main/java/com/sabbir/sonargram/Model.kt \
  app/src/main/java/com/sabbir/sonargram/Footprints.kt \
  app/src/main/java/com/sabbir/sonargram/FineGrid.kt \
  app/src/main/java/com/sabbir/sonargram/Habitat.kt \
  app/src/main/java/com/sabbir/sonargram/Almanac.kt \
  app/src/main/java/com/sabbir/sonargram/VillageConditions.kt \
  app/src/main/java/com/sabbir/sonargram/Exchange.kt \
  app/src/main/java/com/sabbir/sonargram/VillageScenes.kt \
  app/src/main/java/com/sabbir/sonargram/Voyages.kt \
  app/src/main/java/com/sabbir/sonargram/Haat.kt \
  app/src/main/java/com/sabbir/sonargram/Warehouse.kt \
  app/src/main/java/com/sabbir/sonargram/LandRoutes.kt \
  app/src/main/java/com/sabbir/sonargram/Workers.kt \
  app/src/main/java/com/sabbir/sonargram/RemoteConfig.kt \
  app/src/main/java/com/sabbir/sonargram/FieldCare.kt \
  app/src/main/java/com/sabbir/sonargram/LifeStories.kt \
  app/src/main/java/com/sabbir/sonargram/LifeStoryProfiles.kt \
  app/src/main/java/com/sabbir/sonargram/CanalBoat.kt \
  app/src/main/java/com/sabbir/sonargram/RiverBoat.kt \
  app/src/main/java/com/sabbir/sonargram/Simulation.kt \
  app/src/main/java/com/sabbir/sonargram/SaveManager.kt \
  app/src/main/java/com/sabbir/sonargram/Diagnostics.kt \
  app/src/main/java/com/sabbir/sonargram/Engine.kt \
  app/src/main/java/com/sabbir/sonargram/Living.kt \
  app/src/main/java/com/sabbir/sonargram/Nature.kt \
  app/src/main/java/com/sabbir/sonargram/L10n.kt \
  app/src/main/java/com/sabbir/sonargram/TerrainPalette.kt \
  app/src/main/java/com/sabbir/sonargram/Economy.kt \
  app/src/main/java/com/sabbir/sonargram/StoryArc.kt \
  app/src/main/java/com/sabbir/sonargram/Official.kt \
  app/src/main/java/com/sabbir/sonargram/GameTouch.kt \
  app/src/main/java/com/sabbir/sonargram/Inspect.kt \
  app/src/main/java/com/sabbir/sonargram/FoldPanels.kt \
  app/src/main/java/com/sabbir/sonargram/VillageWallet.kt \
  app/src/main/java/com/sabbir/sonargram/VillageWorks.kt \
  app/src/main/java/com/sabbir/sonargram/ToolCatalog.kt \
  app/src/main/java/com/sabbir/sonargram/WaterPhysics.kt \
  app/src/main/java/com/sabbir/sonargram/ErosionPhysics.kt \
  app/src/main/java/com/sabbir/sonargram/WeatherPhysics.kt \
  app/src/main/java/com/sabbir/sonargram/VillageBrain.kt \
  app/src/main/java/com/sabbir/sonargram/MarketBrain.kt \
  app/src/main/java/com/sabbir/sonargram/CropModel.kt \
  app/src/main/java/com/sabbir/sonargram/V12State.kt \
  app/src/main/java/com/sabbir/sonargram/V12Sim.kt \
  app/src/main/java/com/sabbir/sonargram/StoryCast.kt \
  app/src/main/java/com/sabbir/sonargram/StoryThreads.kt \
  app/src/main/java/com/sabbir/sonargram/WorldStory.kt \
  app/src/main/java/com/sabbir/sonargram/LocalQuests.kt \
  app/src/main/java/com/sabbir/sonargram/MapStories.kt \
  app/src/main/java/com/sabbir/sonargram/VillageCalendar.kt \
  tools/test/stub/android/content/Context.kt \
  app/src/main/java/com/sabbir/sonargram/CharInk.kt \
  app/src/main/java/com/sabbir/sonargram/DepthEngine.kt \
  app/src/main/java/com/sabbir/sonargram/LivingArt.kt \
  app/src/main/java/com/sabbir/sonargram/NatureArt.kt \
  app/src/main/java/com/sabbir/sonargram/BuildingArt3D.kt \
  app/src/main/java/com/sabbir/sonargram/CharWeather.kt \
  app/src/main/java/com/sabbir/sonargram/TerrainArt.kt \
  app/src/main/java/com/sabbir/sonargram/ResourceHud.kt \
  app/src/main/java/com/sabbir/sonargram/VillagePanels.kt \
  tools/test/stub/android/graphics/PanelCanvas.kt \
  tools/test/PromoHudSaveTestMain.kt \
  tools/test/TokenRewardsTestMain.kt \
  tools/test/ToolMatrixTestMain.kt \
  tools/test/Audit2TestMain.kt \
  tools/test/AuditTestMain.kt \
  tools/test/TestMain.kt \
  tools/test/V129Benchmark.kt \
  tools/test/V129TestMain.kt \
  tools/test/CanalTradeTestMain.kt \
  tools/test/RuralTestMain.kt \
  tools/test/HaatWarehouseTestMain.kt \
  tools/test/WorkersPathTestMain.kt \
  tools/test/SaveTestMain.kt \
  tools/test/EngineTestMain.kt \
  tools/test/LivingNatureTestMain.kt \
  tools/test/EconomyStoryTestMain.kt \
  tools/test/OfficialTestMain.kt \
  tools/test/V102TestMain.kt \
  tools/test/V11TestMain.kt \
  tools/test/V121TestMain.kt \
  tools/test/V122TestMain.kt \
  tools/test/V123TestMain.kt \
  tools/test/V128TestMain.kt \
  tools/test/V127TestMain.kt
java -Dsonargram.test.filesDir="$OUT/files" \
  -Xmx1200m -cp "$OUT/classes:tools/test/lib/json.jar:$STDLIB" \
  com.sabbir.sonargram.TestMainKt
