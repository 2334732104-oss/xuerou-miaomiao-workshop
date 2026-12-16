package com.serina.maidtweaks;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * Replaces Civilian Aviation's broken RenderType.eyes light cones/flares with
 * vanilla block-light emission. Temporary minecraft:light blocks are moved with
 * the aircraft at its real nav/strobe/landing lamp positions, using vanilla's
 * light engine so lighting behaves exactly like a glowing block.
 *
 * Light levels / blink rules:
 *   navigation red/green : steady level 8
 *   navigation white tail: steady level 6
 *   white strobe         : double flash (4 ticks on, 4 off, 4 on) every 48 ticks, level 15
 *   red beacon           : 8 ticks on every 32 ticks, level 12
 *   landing light        : steady level 14 when engine on and near ground
 *   taxi light           : steady level 10 when engine on and near ground
 */
@EventBusSubscriber(modid = "maidtweaks")
public final class AircraftLightBlockHandler {
    private static final int UPDATE_INTERVAL = 4;
    private static final int STROBE_PERIOD = 48;
    private static final int BEACON_PERIOD = 32;
    private static final double NEAR_GROUND_ON = 20.0;
    private static final double NEAR_GROUND_OFF = 25.0;
    private static final double PLAYER_RANGE_SQR = 128.0 * 128.0;
    private static final String CIVILIAN_CLASS_PREFIX = "net.velleagle.civilian_aviation.entity.";
    private static final String[] FAMILIES = {"skyhawk", "bell206", "bell47g", "comanche", "e500", "pzl37los", "trimotor", "vulcanair"};

    private static final Map<String, List<LightSpec>> SPEC_CACHE = new ConcurrentHashMap<>();
    private static final Map<ResourceKey<Level>, Map<BlockPos, Integer>> PLACED = new HashMap<>();
    private static final Map<UUID, Boolean> NEAR_GROUND = new HashMap<>();
    private static final Map<Class<?>, EntityAccess> ACCESS_CACHE = new ConcurrentHashMap<>();
    private static final AtomicBoolean LOGGED_ACTIVE = new AtomicBoolean(false);

    private AircraftLightBlockHandler() {
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % UPDATE_INTERVAL != 0) return;
        long gameTime = server.overworld() != null ? server.overworld().getGameTime() : 0L;
        for (ServerLevel level : server.getAllLevels()) {
            Map<BlockPos, Integer> desired = new HashMap<>();
            List<ServerPlayer> players = level.players();
            if (!players.isEmpty()) {
                gameTime = level.getGameTime();
                for (Entity entity : level.getAllEntities()) {
                    if (entity.isRemoved()) continue;
                    if (!entity.getClass().getName().startsWith(CIVILIAN_CLASS_PREFIX)) continue;
                    EntityAccess access = accessFor(entity.getClass());
                    if (access == null) continue;
                    try {
                        if (!((Boolean) access.lightsOn.invoke(entity)).booleanValue()) continue;
                        float engineTarget = ((Number) access.engineTarget.invoke(entity)).floatValue();
                        if (engineTarget <= 0.0f) continue;
                        boolean nearPlayer = false;
                        for (ServerPlayer player : players) {
                            if (player.distanceToSqr(entity) <= PLAYER_RANGE_SQR) {
                                nearPlayer = true;
                                break;
                            }
                        }
                        if (!nearPlayer) continue;
                        String path = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath();
                        List<LightSpec> specs = SPEC_CACHE.computeIfAbsent(path, AircraftLightBlockHandler::loadSpecs);
                        if (specs.isEmpty()) continue;
                        Matrix4f transform = (Matrix4f) access.vehicleTransform.invoke(entity);
                        boolean nearGround = isNearGround(level, entity);
                        for (LightSpec spec : specs) {
                            int light = lightLevel(spec.kind, gameTime, nearGround);
                            if (light <= 0) continue;
                            Vector4f world = new Vector4f(spec.x, spec.y, spec.z, 1.0f);
                            transform.transform(world);
                            BlockPos pos = BlockPos.containing(world.x, world.y, world.z);
                            if (!level.isLoaded(pos)) continue;
                            BlockState existing = level.getBlockState(pos);
                            if (!existing.isAir() && !existing.is(Blocks.LIGHT)) continue;
                            desired.merge(pos, light, Math::max);
                            if (LOGGED_ACTIVE.compareAndSet(false, true)) {
                                MaidTweaksMod.LOGGER.info("[maidtweaks] vanilla block-light aircraft navigation lights active");
                            }
                        }
                    } catch (Throwable ignored) {
                    }
                }
            }
            reconcile(level, desired);
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        for (ServerLevel level : event.getServer().getAllLevels()) {
            reconcile(level, Map.of());
        }
        PLACED.clear();
        NEAR_GROUND.clear();
    }

    private static void reconcile(ServerLevel level, Map<BlockPos, Integer> desired) {
        Map<BlockPos, Integer> placed = PLACED.computeIfAbsent(level.dimension(), key -> new HashMap<>());
        Iterator<Map.Entry<BlockPos, Integer>> it = placed.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<BlockPos, Integer> entry = it.next();
            BlockPos pos = entry.getKey();
            if (desired.containsKey(pos)) continue;
            if (level.isLoaded(pos)) {
                BlockState state = level.getBlockState(pos);
                if (state.is(Blocks.LIGHT)) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                }
                it.remove();
            }
        }
        for (Map.Entry<BlockPos, Integer> entry : desired.entrySet()) {
            BlockPos pos = entry.getKey();
            int light = entry.getValue();
            if (!level.isLoaded(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (!state.isAir() && !state.is(Blocks.LIGHT)) {
                placed.remove(pos);
                continue;
            }
            boolean isLight = state.is(Blocks.LIGHT);
            int current = isLight ? state.getValue(LightBlock.LEVEL) : 0;
            if (!isLight || current != light) {
                level.setBlock(pos, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, light), 3);
            }
            placed.put(pos, light);
        }
    }

    private static boolean isNearGround(ServerLevel level, Entity entity) {
        int groundY = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(entity.getX()), Mth.floor(entity.getZ()));
        double altitude = entity.getY() - groundY;
        Boolean previous = NEAR_GROUND.get(entity.getUUID());
        boolean near = previous != null && previous;
        if (altitude < NEAR_GROUND_ON) {
            near = true;
        } else if (altitude > NEAR_GROUND_OFF) {
            near = false;
        }
        NEAR_GROUND.put(entity.getUUID(), near);
        return near;
    }

    private static int lightLevel(Kind kind, long gameTime, boolean nearGround) {
        return switch (kind) {
            case NAV_RED, NAV_GREEN -> 8;
            case NAV_WHITE -> 6;
            case STROBE_WHITE -> {
                long t = Math.floorMod(gameTime, (long) STROBE_PERIOD);
                yield (t < 4L || (t >= 8L && t < 12L)) ? 15 : 0;
            }
            case BEACON_RED -> {
                long t = Math.floorMod(gameTime, (long) BEACON_PERIOD);
                yield t < 8L ? 12 : 0;
            }
            case LANDING -> nearGround ? 14 : 0;
            case TAXI -> nearGround ? 10 : 0;
        };
    }

    private static EntityAccess accessFor(Class<?> clazz) {
        return ACCESS_CACHE.computeIfAbsent(clazz, c -> {
            try {
                Method lightsOn = c.getMethod("areLightsOn");
                Method engineTarget = c.getMethod("getEngineTarget");
                Method transform = c.getMethod("getVehicleTransform");
                return new EntityAccess(lightsOn, engineTarget, transform);
            } catch (Throwable ignored) {
                return null;
            }
        });
    }

    private static List<LightSpec> loadSpecs(String entityPath) {
        String family = null;
        for (String candidate : FAMILIES) {
            if (entityPath.startsWith(candidate)) {
                family = candidate;
                break;
            }
        }
        if (family == null) return List.of();
        Path jarPath = civilianJarPath();
        if (jarPath == null) return List.of();
        try (ZipFile zip = new ZipFile(jarPath.toFile())) {
            String lightJson = readEntry(zip, "assets/civilian_aviation/lights/" + family + ".json");
            String modelJson = readEntry(zip, "assets/civilian_aviation/objects/" + entityPath + ".bbmodel");
            if (modelJson == null) {
                modelJson = readEntry(zip, "assets/civilian_aviation/objects/" + family + ".bbmodel");
            }
            if (lightJson == null || modelJson == null) return List.of();
            Map<String, float[]> centers = parseModelCenters(JsonParser.parseString(modelJson).getAsJsonObject());
            JsonObject root = JsonParser.parseString(lightJson).getAsJsonObject();
            List<LightSpec> specs = new ArrayList<>();
            if (root.has("lights")) {
                for (JsonElement element : root.getAsJsonArray("lights")) {
                    JsonObject light = element.getAsJsonObject();
                    if (!light.has("objectName")) continue;
                    String name = light.get("objectName").getAsString();
                    float[] center = centers.get(name);
                    if (center == null) continue;
                    Kind kind = classify(name, light);
                    if (kind == null) continue;
                    specs.add(new LightSpec(center[0], center[1], center[2], kind));
                }
            }
            return List.copyOf(specs);
        } catch (Throwable ignored) {
            return List.of();
        }
    }

    private static Kind classify(String name, JsonObject light) {
        String lower = name.toLowerCase(Locale.ROOT).replaceFirst("^[&$]+", "");
        if (lower.startsWith("light_")) return null; // cockpit annunciator panels, not exterior lamps
        int rgb = 0xFFFFFF;
        if (light.has("color")) {
            try {
                rgb = Integer.parseInt(light.get("color").getAsString(), 16);
            } catch (Throwable ignored) {
            }
        }
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        boolean red = r >= 180 && g <= 120 && b <= 120;
        if (lower.contains("strobe")) {
            return red || lower.contains("red") ? Kind.BEACON_RED : Kind.STROBE_WHITE;
        }
        if (lower.contains("navigation") || lower.startsWith("nav_") || lower.contains("nav_light")) {
            if (red || lower.contains("red")) return Kind.NAV_RED;
            if (lower.contains("green") || (g >= 180 && r <= 120 && b <= 120)) return Kind.NAV_GREEN;
            return Kind.NAV_WHITE;
        }
        if (lower.contains("landing")) return Kind.LANDING;
        if (lower.contains("taxi")) return Kind.TAXI;
        return null;
    }

    private static Map<String, float[]> parseModelCenters(JsonObject model) {
        Map<String, float[]> centers = new HashMap<>();
        if (!model.has("elements")) return centers;
        for (JsonElement element : model.getAsJsonArray("elements")) {
            JsonObject obj = element.getAsJsonObject();
            String name = obj.has("name") ? obj.get("name").getAsString() : "";
            if (name.isEmpty()) continue;
            float[] center = parseElementCenter(obj);
            if (center != null) centers.putIfAbsent(name, center);
        }
        return centers;
    }

    private static float[] parseElementCenter(JsonObject element) {
        try {
            if (element.has("from") && element.has("to") && !element.get("from").isJsonNull() && !element.get("to").isJsonNull()) {
                JsonArray a = element.getAsJsonArray("from");
                JsonArray b = element.getAsJsonArray("to");
                float x0 = Math.min(a.get(0).getAsFloat(), b.get(0).getAsFloat()) / 16.0f;
                float x1 = Math.max(a.get(0).getAsFloat(), b.get(0).getAsFloat()) / 16.0f;
                float y0 = Math.min(a.get(1).getAsFloat(), b.get(1).getAsFloat()) / 16.0f;
                float y1 = Math.max(a.get(1).getAsFloat(), b.get(1).getAsFloat()) / 16.0f;
                float z0 = Math.min(a.get(2).getAsFloat(), b.get(2).getAsFloat()) / 16.0f;
                float z1 = Math.max(a.get(2).getAsFloat(), b.get(2).getAsFloat()) / 16.0f;
                return new float[]{(x0 + x1) * 0.5f, (y0 + y1) * 0.5f, (z0 + z1) * 0.5f};
            }
            if (element.has("vertices") && element.get("vertices").isJsonObject()) {
                float ox = 0.0f, oy = 0.0f, oz = 0.0f;
                if (element.has("origin") && element.get("origin").isJsonArray()) {
                    JsonArray origin = element.getAsJsonArray("origin");
                    ox = origin.get(0).getAsFloat();
                    oy = origin.get(1).getAsFloat();
                    oz = origin.get(2).getAsFloat();
                }
                float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, minZ = Float.MAX_VALUE;
                float maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;
                for (Map.Entry<String, JsonElement> entry : element.getAsJsonObject("vertices").entrySet()) {
                    JsonArray v = entry.getValue().getAsJsonArray();
                    float x = v.get(0).getAsFloat() + ox;
                    float y = v.get(1).getAsFloat() + oy;
                    float z = v.get(2).getAsFloat() + oz;
                    minX = Math.min(minX, x); maxX = Math.max(maxX, x);
                    minY = Math.min(minY, y); maxY = Math.max(maxY, y);
                    minZ = Math.min(minZ, z); maxZ = Math.max(maxZ, z);
                }
                if (minX == Float.MAX_VALUE) return null;
                return new float[]{(minX + maxX) / 32.0f, (minY + maxY) / 32.0f, (minZ + maxZ) / 32.0f};
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static String readEntry(ZipFile zip, String name) {
        try {
            ZipEntry entry = zip.getEntry(name);
            if (entry == null) return null;
            try (InputStream in = zip.getInputStream(entry)) {
                return new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Path civilianJarPath() {
        try {
            Class<?> civ = Class.forName("net.velleagle.civilian_aviation.CivilianAviation");
            URL location = civ.getProtectionDomain().getCodeSource().getLocation();
            File file = new File(location.toURI());
            if (file.isFile()) return file.toPath();
        } catch (Throwable ignored) {
        }
        return null;
    }

    private enum Kind {
        NAV_RED, NAV_GREEN, NAV_WHITE, STROBE_WHITE, BEACON_RED, LANDING, TAXI
    }

    private record LightSpec(float x, float y, float z, Kind kind) {
    }

    private record EntityAccess(Method lightsOn, Method engineTarget, Method vehicleTransform) {
    }
}
