package com.serina.maidtweaks.client;

import com.serina.maidtweaks.MaidTweaksMod;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Keeps the user's selected resource packs from being silently dropped from
 * options.txt (for example when the game exits after a failed mod load).
 * While the Pack Selection screen is open the user's edits are respected and
 * the new list becomes the locked baseline on close.
 */
@EventBusSubscriber(modid = "maidtweaks", value = Dist.CLIENT)
public final class ResourcePackLock {
    private static int ticks;
    private static boolean initialized;
    private static boolean wasEditing;
    private static boolean pendingReload;
    private static boolean loggedActive;
    private static List<String> golden = List.of();

    private ResourcePackLock() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.options == null) return;
        if (!initialized) {
            initialized = true;
            golden = loadGolden();
            if (golden.isEmpty()) {
                golden = new ArrayList<>(mc.options.resourcePacks);
                if (!golden.isEmpty()) writeGolden(golden);
            }
            if (!golden.isEmpty() && !loggedActive) {
                loggedActive = true;
                MaidTweaksMod.LOGGER.info("[maidtweaks] resource pack lock active ({} packs)", golden.size());
            }
        }

        if (isEditingResourcePacks(mc)) {
            wasEditing = true;
            return;
        }
        if (wasEditing) {
            wasEditing = false;
            List<String> current = new ArrayList<>(mc.options.resourcePacks);
            if (!current.isEmpty() && !current.equals(golden)) {
                golden = current;
                writeGolden(current);
                MaidTweaksMod.LOGGER.info("[maidtweaks] captured {} resource packs as new locked baseline", current.size());
            }
        }

        if (isLockDisabled()) return;
        if (++ticks % 40 != 0) return;
        int restored = ensureGolden(mc.options);
        if (restored > 0) {
            try {
                mc.options.save();
            } catch (Throwable ignored) {
            }
            pendingReload = true;
            MaidTweaksMod.LOGGER.info("[maidtweaks] restored {} missing resource pack(s)", restored);
        }
        if (pendingReload && mc.screen == null) {
            pendingReload = false;
            try {
                mc.reloadResourcePacks();
            } catch (Throwable ignored) {
            }
        }
    }

    public static int ensureBeforeSave(Minecraft mc) {
        if (mc == null || mc.options == null) return 0;
        if (isLockDisabled() || isEditingResourcePacks(mc)) return 0;
        if (golden.isEmpty()) golden = loadGolden();
        if (golden.isEmpty()) return 0;
        return ensureGolden(mc.options);
    }

    public static boolean isEditingResourcePacks(Minecraft mc) {
        if (mc == null || mc.screen == null) return false;
        if (mc.screen instanceof PackSelectionScreen) return true;
        String name = mc.screen.getClass().getName().toLowerCase(Locale.ROOT);
        return name.contains("packselection") || name.contains("resourcepack");
    }

    private static int ensureGolden(Options options) {
        if (golden.isEmpty()) return 0;
        List<String> current = new ArrayList<>(options.resourcePacks);
        int missing = 0;
        for (String pack : golden) {
            if (!current.contains(pack)) ++missing;
        }
        if (missing == 0) return 0;
        List<String> desired = new ArrayList<>(golden);
        for (String pack : current) {
            if (!desired.contains(pack)) desired.add(pack);
        }
        options.resourcePacks = desired;
        return missing;
    }

    private static boolean isLockDisabled() {
        try {
            return Files.exists(dir().resolve("resourcepacks-lock.off"));
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static List<String> loadGolden() {
        try {
            Path path = dir().resolve("resourcepacks-golden.txt");
            if (!Files.exists(path)) return List.of();
            List<String> packs = new ArrayList<>();
            for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
                String s = line.trim();
                if (s.isEmpty() || s.startsWith("#")) continue;
                if (!packs.contains(s)) packs.add(s);
            }
            return packs;
        } catch (Throwable ignored) {
            return List.of();
        }
    }

    private static void writeGolden(List<String> packs) {
        try {
            Path path = dir().resolve("resourcepacks-golden.txt");
            List<String> lines = new ArrayList<>(packs.size() + 1);
            lines.add("# Managed by maidtweaks; selected resource packs are locked and restored on startup.");
            lines.addAll(packs);
            Files.write(path, lines, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
        } catch (Throwable ignored) {
        }
    }

    private static Path dir() throws Exception {
        Path path = FMLPaths.CONFIGDIR.get().resolve("maidtweaks");
        Files.createDirectories(path);
        return path;
    }
}
