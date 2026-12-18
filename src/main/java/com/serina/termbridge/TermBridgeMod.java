package com.serina.termbridge;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.slf4j.Logger;

@Mod("termbridge")
public final class TermBridgeMod {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static int ticks;
    private static String pendingOpen;
    private static Path cachedDir;

    public TermBridgeMod() {
        writeLog("termbridge loaded");
    }

    @EventBusSubscriber(modid = "termbridge")
    public static final class Events {
        @SubscribeEvent
        public static void onClientTick(ClientTickEvent.Post event) {
            if (++ticks % 10 != 0) return;
            try {
                Minecraft mc = Minecraft.getInstance();
                if (pendingOpen != null && mc.level == null && mc.screen instanceof TitleScreen) {
                    String world = pendingOpen;
                    pendingOpen = null;
                    writeLog("opening world " + world);
                    mc.createWorldOpenFlows().openWorld(world, () -> writeLog("openWorld callback for " + world));
                }
                Path cmdFile = dir().resolve("command.txt");
                if (Files.exists(cmdFile)) {
                    List<String> lines = Files.readAllLines(cmdFile, StandardCharsets.UTF_8);
                    Files.deleteIfExists(cmdFile);
                    for (String raw : lines) {
                        String line = raw.trim();
                        if (line.isEmpty()) continue;
                        handle(mc, line);
                    }
                }
                AgentBridge.poll(mc);
            } catch (Throwable t) {
                writeLog("tick error: " + t);
            }
        }
    }

    private static void handle(Minecraft mc, String line) {
        try {
            if (line.startsWith("open ")) {
                String world = line.substring(5).trim();
                if (mc.level != null) {
                    writeLog("already in world; ignoring open " + world);
                } else if (mc.screen instanceof TitleScreen) {
                    writeLog("opening world " + world);
                    mc.createWorldOpenFlows().openWorld(world, () -> writeLog("openWorld callback for " + world));
                } else {
                    pendingOpen = world;
                    writeLog("queued open " + world + " (screen=" + screenName(mc) + ")");
                }
            } else if (line.equals("status")) {
                writeLog(status(mc));
            } else if (line.startsWith("cmd ")) {
                String cmd = line.substring(4).trim();
                if (cmd.startsWith("/")) cmd = cmd.substring(1);
                MinecraftServer server = mc.getSingleplayerServer();
                if (server == null) {
                    writeLog("cmd rejected (no integrated server): " + cmd);
                } else {
                    final String command = cmd;
                    server.execute(() -> {
                        try {
                            CommandSourceStack source = server.createCommandSourceStack()
                                .withCallback((success, result) -> writeLog("cmd result ok=" + success + " result=" + result + " :: " + command));
                            server.getCommands().performPrefixedCommand(source, command);
                        } catch (Throwable t) {
                            writeLog("cmd error :: " + command + " :: " + t);
                        }
                    });
                }
            } else if (line.startsWith("ccmd ")) {
                String cmd = line.substring(5).trim();
                if (cmd.startsWith("/")) cmd = cmd.substring(1);
                final String command = cmd;
                if (mc.player == null || mc.getConnection() == null) {
                    writeLog("ccmd rejected (no player/connection): " + command);
                } else {
                    mc.execute(() -> {
                        try {
                            mc.player.connection.sendCommand(command);
                            writeLog("ccmd sent :: " + command);
                        } catch (Throwable t) {
                            writeLog("ccmd error :: " + command + " :: " + t);
                        }
                    });
                }
            } else if (line.equals("quit")) {
                writeLog("quit requested");
                mc.stop();
            } else {
                writeLog("unknown command: " + line);
            }
        } catch (Throwable t) {
            writeLog("handle error for [" + line + "]: " + t);
        }
    }

    private static String screenName(Minecraft mc) {
        return mc.screen == null ? "none" : mc.screen.getClass().getName();
    }

    private static String status(Minecraft mc) {
        MinecraftServer server = mc.getSingleplayerServer();
        String dim = mc.level == null ? "none" : mc.level.dimension().location().toString();
        String pos = "none";
        if (mc.player != null) pos = String.format(java.util.Locale.ROOT, "%.2f, %.2f, %.2f", mc.player.getX(), mc.player.getY(), mc.player.getZ());
        return "status screen=" + screenName(mc) + " level=" + dim + " pos=" + pos + " integratedServer=" + (server != null) + " world=" + (server == null ? "none" : server.getWorldData().getLevelName());
    }

    private static Path dir() throws IOException {
        if (cachedDir == null) {
            Path p = FMLPaths.CONFIGDIR.get().resolve("termbridge");
            Files.createDirectories(p);
            cachedDir = p;
        }
        return cachedDir;
    }

    private static synchronized void writeLog(String msg) {
        try {
            String line = "[" + LocalDateTime.now().format(TS) + "] " + msg + System.lineSeparator();
            Files.writeString(dir().resolve("status.log"), line, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            LOGGER.info("[termbridge] {}", msg);
        } catch (Throwable t) {
            LOGGER.warn("[termbridge] log write failed", t);
        }
    }
}
