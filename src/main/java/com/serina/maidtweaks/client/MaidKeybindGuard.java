package com.serina.maidtweaks.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.serina.maidtweaks.MaidTweaksMod;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.settings.KeyModifier;

@EventBusSubscriber(modid = "maidtweaks", value = Dist.CLIENT)
public final class MaidKeybindGuard {
    private static final int CHECK_INTERVAL_TICKS = 10;
    private static int ticks;
    private static long lastModified = Long.MIN_VALUE;
    private static Map<String, String> golden = Map.of();
    private static boolean loggedActive;
    private static Path cachedDir;
    private static boolean checkedOptionsFreshness;
    private static boolean wasEditingKeybinds;

    private MaidKeybindGuard() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.options == null) return;

        if (!checkedOptionsFreshness) {
            checkedOptionsFreshness = true;
            MaidKeybindGuard.adoptExternalOptionsIfNewer();
        }

        // Never fight the user while they are in the Controls / Key Binds screen.
        if (MaidKeybindGuard.isEditingKeybinds(mc)) {
            wasEditingKeybinds = true;
            return;
        }
        if (wasEditingKeybinds) {
            wasEditingKeybinds = false;
            // OptionsKeybindMixin also captures on save; this covers unusual close paths.
            MaidKeybindGuard.capture(mc, false);
        }

        if (MaidKeybindGuard.isGuardDisabled()) return;
        if (++ticks % CHECK_INTERVAL_TICKS != 0) return;

        int changed = MaidKeybindGuard.apply(mc, true);
        if (changed > 0) {
            try {
                mc.options.save();
            } catch (Throwable ignored) {
            }
        }
    }

    public static boolean isEditingKeybinds(Minecraft mc) {
        if (mc == null || mc.screen == null) return false;
        if (mc.screen instanceof KeyBindsScreen) return true;
        String name = mc.screen.getClass().getName().toLowerCase(Locale.ROOT);
        return name.contains("keybind") || name.contains("controls");
    }

    /**
     * Save the current in-memory key mappings as the new protected baseline.
     * Called when the user closes the Key Binds screen / Options.save() runs while editing.
     */
    public static int capture(Minecraft mc, boolean log) {
        if (mc == null || mc.options == null) return 0;
        Map<String, String> map = new LinkedHashMap<>();
        for (KeyMapping mapping : mc.options.keyMappings) {
            String current = mapping.saveString();
            KeyModifier modifier = mapping.getKeyModifier();
            if (modifier != KeyModifier.NONE) current = current + ":" + modifier;
            map.put("key_" + mapping.getName(), current);
        }
        try {
            if (MaidKeybindGuard.writeGolden(map)) {
                if (log) {
                    MaidTweaksMod.LOGGER.info("[maidtweaks] captured {} user keybindings as new golden snapshot", map.size());
                }
            }
        } catch (Throwable t) {
            MaidTweaksMod.LOGGER.warn("[maidtweaks] failed to capture keybindings: {}", t.toString());
        }
        return map.size();
    }

    public static int apply(Minecraft mc, boolean log) {
        Map<String, String> snapshot = MaidKeybindGuard.loadGolden();
        if (snapshot.isEmpty()) return 0;
        if (!loggedActive && log) {
            loggedActive = true;
            MaidTweaksMod.LOGGER.info("[maidtweaks] keybind guard active ({} golden bindings)", snapshot.size());
        }
        int changed = 0;
        for (KeyMapping mapping : mc.options.keyMappings) {
            String id = "key_" + mapping.getName();
            String target = snapshot.getOrDefault(id, "key.keyboard.unknown");
            String current = mapping.saveString();
            KeyModifier currentModifier = mapping.getKeyModifier();
            if (currentModifier != KeyModifier.NONE) current = current + ":" + currentModifier;
            if (current.equals(target)) continue;
            try {
                String base = target;
                KeyModifier modifier = KeyModifier.NONE;
                int colon = target.lastIndexOf(':');
                if (colon > 0) {
                    String suffix = target.substring(colon + 1);
                    if ("ALT".equals(suffix) || "CONTROL".equals(suffix) || "SHIFT".equals(suffix)) {
                        modifier = KeyModifier.valueFromString(suffix);
                        base = target.substring(0, colon);
                    }
                }
                mapping.setKeyModifierAndCode(modifier, InputConstants.getKey(base));
                ++changed;
            } catch (Throwable t) {
                MaidTweaksMod.LOGGER.warn("[maidtweaks] keybind guard failed for {}={}: {}", id, target, t.toString());
            }
        }
        if (changed > 0) {
            KeyMapping.resetMapping();
            if (log) MaidTweaksMod.LOGGER.info("[maidtweaks] keybind guard restored {} binding(s) from golden snapshot", changed);
        }
        return changed;
    }

    public static boolean isGuardDisabled() {
        try {
            return Files.exists(MaidKeybindGuard.dir().resolve("keybinds-guard.off"));
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * If options.txt was edited outside the game (or saved after a user edit),
     * adopt it as the new baseline instead of overwriting the user's choices.
     */
    private static void adoptExternalOptionsIfNewer() {
        try {
            Path optionsPath = FMLPaths.GAMEDIR.get().resolve("options.txt");
            if (!Files.exists(optionsPath)) return;
            Map<String, String> map = new LinkedHashMap<>();
            for (String line : Files.readAllLines(optionsPath, StandardCharsets.UTF_8)) {
                String s = line.trim();
                if (!s.startsWith("key_")) continue;
                int idx = s.indexOf(':');
                if (idx > 0) map.put(s.substring(0, idx), s.substring(idx + 1).trim());
            }
            if (map.isEmpty()) return;
            // Respect any keybind changes written to options.txt (in-game or manual edits).
            Map<String, String> existing = MaidKeybindGuard.loadGolden();
            if (map.equals(existing)) return;
            if (!existing.isEmpty() && map.size() < existing.size() - 5) {
                MaidTweaksMod.LOGGER.warn("[maidtweaks] options.txt keybind map looks incomplete ({} vs {} golden); keeping golden snapshot", map.size(), existing.size());
                return;
            }
            if (MaidKeybindGuard.writeGolden(map)) {
                MaidTweaksMod.LOGGER.info("[maidtweaks] adopted options.txt keybindings as golden ({} entries)", map.size());
            }
        } catch (Throwable ignored) {
        }
    }

    private static boolean writeGolden(Map<String, String> map) throws Exception {
        if (map.isEmpty()) return false;
        if (map.equals(golden)) return false;
        Path path = MaidKeybindGuard.dir().resolve("keybinds-golden.txt");
        List<String> lines = new ArrayList<>(map.size() + 1);
        lines.add("# Managed by maidtweaks; user Key Binds changes are captured automatically.");
        for (Map.Entry<String, String> entry : map.entrySet()) {
            lines.add(entry.getKey() + ":" + entry.getValue());
        }
        Files.write(path, lines, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
        golden = new HashMap<>(map);
        lastModified = Files.getLastModifiedTime(path).toMillis();
        return true;
    }

    private static Map<String, String> loadGolden() {
        try {
            Path path = MaidKeybindGuard.dir().resolve("keybinds-golden.txt");
            if (!Files.exists(path)) return Map.of();
            long mtime = Files.getLastModifiedTime(path).toMillis();
            if (mtime == lastModified) return golden;
            Map<String, String> map = new HashMap<>();
            for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
                String s = line.trim();
                if (!s.startsWith("key_") || s.startsWith("#")) continue;
                int idx = s.indexOf(':');
                if (idx > 0) map.put(s.substring(0, idx), s.substring(idx + 1));
            }
            golden = map;
            lastModified = mtime;
            return golden;
        } catch (Throwable ignored) {
            return golden;
        }
    }

    private static Path dir() throws Exception {
        if (cachedDir == null) {
            Path path = FMLPaths.CONFIGDIR.get().resolve("maidtweaks");
            Files.createDirectories(path);
            cachedDir = path;
        }
        return cachedDir;
    }
}
