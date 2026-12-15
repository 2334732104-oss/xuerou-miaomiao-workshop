package com.serina.maidtweaks;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Runtime bridge to Civillis (civil) home-area APIs. Reflection keeps the mod
 * buildable without Civillis installed and works with intermediary-mapped
 * Modrinth artifacts as well.
 */
public final class CivilHomeCompat {
    private static final long CACHE_TTL_TICKS = 100L;
    private static final int CACHE_MAX = 4096;
    private static final Map<ChunkKey, CachedHigh> HIGH_CACHE = new ConcurrentHashMap<>();

    private static boolean resolved;
    private static Method getTownCenterTrackerMethod;
    private static Method isInitializedMethod;
    private static Method allEntriesInDimMethod;
    private static Method entryXMethod;
    private static Method entryYMethod;
    private static Method entryZMethod;
    private static Method entryLevelMethod;
    private static Method atLecternMethod;
    private static Method containsMethod;
    private static Method voxelKeyFromMethod;
    private static Method classifyMethod;
    private static Method resultKindMethod;
    private static Object highEnumValue;

    private CivilHomeCompat() {
    }

    public static boolean isInCivilHomeArea(ServerLevel level, BlockPos home, BlockPos pos) {
        if (!ensureResolved()) return false;
        try {
            String dim = level.dimension().location().toString();
            Object tracker = getTownCenterTrackerMethod.invoke(null);
            if (tracker != null && Boolean.TRUE.equals(isInitializedMethod.invoke(tracker))) {
                Object entries = allEntriesInDimMethod.invoke(tracker, dim);
                if (entries instanceof Iterable<?> iterable) {
                    for (Object entry : iterable) {
                        int x = (Integer) entryXMethod.invoke(entry);
                        int y = (Integer) entryYMethod.invoke(entry);
                        int z = (Integer) entryZMethod.invoke(entry);
                        int levelValue = (Integer) entryLevelMethod.invoke(entry);
                        Object aabb = atLecternMethod.invoke(null, new BlockPos(x, y, z), levelValue);
                        if (Boolean.TRUE.equals(containsMethod.invoke(aabb, home))
                                && Boolean.TRUE.equals(containsMethod.invoke(aabb, pos))) {
                            return true;
                        }
                    }
                }
            }
            if (!isHighCivilization(level, dim, home)) return false;
            return isHighCivilization(level, dim, pos);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean isHighCivilization(ServerLevel level, String dim, BlockPos pos) {
        long now = level.getGameTime();
        ChunkKey key = new ChunkKey(dim, pos.getX() >> 4, pos.getZ() >> 4, Math.floorDiv(pos.getY(), 16));
        CachedHigh cached = HIGH_CACHE.get(key);
        if (cached != null && cached.expires() > now) return cached.high();
        if (HIGH_CACHE.size() > CACHE_MAX) HIGH_CACHE.clear();
        boolean high = false;
        try {
            Object voxelKey = voxelKeyFromMethod.invoke(null, pos);
            Object result = classifyMethod.invoke(null, level, voxelKey);
            Object kind = resultKindMethod.invoke(result);
            high = kind == highEnumValue;
        } catch (Throwable ignored) {
        }
        HIGH_CACHE.put(key, new CachedHigh(high, now + CACHE_TTL_TICKS));
        return high;
    }

    private static synchronized boolean ensureResolved() {
        if (resolved) return highEnumValue != null && classifyMethod != null;
        resolved = true;
        try {
            ClassLoader cl = CivilHomeCompat.class.getClassLoader();
            Class<?> services = Class.forName("civil.CivilServices", false, cl);
            Class<?> trackerClass = Class.forName("civil.civilization.TownCenterTracker", false, cl);
            Class<?> entryClass = Class.forName("civil.civilization.TownCenterTracker$TownCenterEntry", false, cl);
            Class<?> aabbClass = Class.forName("civil.civilization.TownCenterAabb", false, cl);
            Class<?> classifierClass = Class.forName("civil.civilization.CivilRegionClassifier", false, cl);
            Class<?> resultClass = Class.forName("civil.civilization.CivilRegionClassifier$ClassifyResult", false, cl);
            Class<?> kindClass = Class.forName("civil.civilization.CivilRegionKind", false, cl);
            Class<?> keyClass = Class.forName("civil.civilization.VoxelChunkKey", false, cl);

            getTownCenterTrackerMethod = services.getMethod("getTownCenterTracker");
            isInitializedMethod = trackerClass.getMethod("isInitialized");
            allEntriesInDimMethod = trackerClass.getMethod("allEntriesInDim", String.class);
            entryXMethod = entryClass.getMethod("x");
            entryYMethod = entryClass.getMethod("y");
            entryZMethod = entryClass.getMethod("z");
            entryLevelMethod = entryClass.getMethod("level");
            atLecternMethod = aabbClass.getMethod("atLectern", BlockPos.class, int.class);
            containsMethod = aabbClass.getMethod("contains", BlockPos.class);
            voxelKeyFromMethod = keyClass.getMethod("from", BlockPos.class);
            classifyMethod = classifierClass.getMethod("classify", ServerLevel.class, keyClass);
            resultKindMethod = resultClass.getMethod("kind");
            highEnumValue = kindClass.getField("HIGH").get(null);
        } catch (Throwable ignored) {
            highEnumValue = null;
            classifyMethod = null;
        }
        return highEnumValue != null && classifyMethod != null;
    }

    private record ChunkKey(String dim, int cx, int cz, int sy) {
    }

    private record CachedHigh(boolean high, long expires) {
    }
}
