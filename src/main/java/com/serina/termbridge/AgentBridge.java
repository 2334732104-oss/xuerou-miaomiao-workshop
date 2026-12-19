package com.serina.termbridge;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Collection;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLPaths;

/**
 * Test-only structured agent bridge, kept inside TermBridge (never in a
 * gameplay mod). A local process writes agent-request.json and reads the
 * atomic agent-response.json. Actions are executed on the integrated server
 * thread through real server-side player interaction entry points.
 */
final class AgentBridge {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("termbridge");
    private static volatile boolean busy;

    private AgentBridge() {
    }

    static synchronized void poll(Minecraft mc) {
        if (busy) return;
        try {
            Path dir = FMLPaths.CONFIGDIR.get().resolve("termbridge");
            Files.createDirectories(dir);
            Path request = dir.resolve("agent-request.json");
            if (!Files.isRegularFile(request)) return;
            String text = Files.readString(request, StandardCharsets.UTF_8);
            Files.deleteIfExists(request);
            JsonObject req = JsonParser.parseString(text).getAsJsonObject();
            String id = req.has("id") ? req.get("id").getAsString() : "";
            String action = req.has("action") ? req.get("action").getAsString() : "";
            MinecraftServer server = mc.getSingleplayerServer();
            if (server == null || mc.player == null) {
                respond(false, id, action, null, "no integrated server/player loaded");
                return;
            }
            busy = true;
            server.execute(() -> {
                try {
                    JsonElement result = execute(server, mc.player.getUUID(), req, action);
                    respond(true, id, action, result, null);
                } catch (Throwable t) {
                    respond(false, id, action, null, t.getClass().getSimpleName() + ": " + t.getMessage());
                } finally {
                    busy = false;
                }
            });
        } catch (Throwable t) {
            busy = false;
            try {
                respond(false, "", "", null, "request parse error: " + t);
            } catch (Throwable ignored) {
            }
        }
    }

    private static JsonElement execute(MinecraftServer server, UUID playerId, JsonObject req, String action) {
        ServerPlayer player = server.getPlayerList().getPlayer(playerId);
        if (player == null) throw new IllegalArgumentException("player not online");
        ServerLevel level = player.serverLevel();
        switch (action) {
            case "state":
                return state(server, player, req);
            case "use_block":
                return useBlock(player, level, req);
            case "use_item":
                return useItem(player, level, req);
            case "use_entity":
                return useEntity(player, req);
            case "attack":
                return attack(player, req);
            case "select_slot":
                return selectSlot(player, req);
            case "look_at":
                return lookAt(player, req);
            case "save":
                boolean ok = server.saveEverything(false, true, true);
                JsonObject saved = new JsonObject();
                saved.addProperty("saved", ok);
                return saved;
            case "maid_tasks":
                try {
                    return maidTasks();
                } catch (Throwable t) {
                    throw new IllegalStateException("maid_tasks unavailable: " + t);
                }
            case "set_maid_task":
                try {
                    return setMaidTask(server, req);
                } catch (Throwable t) {
                    throw new IllegalStateException("set_maid_task failed: " + t);
                }
            case "set_maid_schedule":
                try {
                    return setMaidSchedule(server, req);
                } catch (Throwable t) {
                    throw new IllegalStateException("set_maid_schedule failed: " + t);
                }
            case "set_maid_home":
                try {
                    return setMaidHome(server, req);
                } catch (Throwable t) {
                    throw new IllegalStateException("set_maid_home failed: " + t);
                }
            default:
                throw new IllegalArgumentException("unknown agent action: " + action);
        }
    }

    private static InteractionHand hand(JsonObject req) {
        String h = req.has("hand") ? req.get("hand").getAsString() : "main";
        if (!h.equals("main") && !h.equals("off")) throw new IllegalArgumentException("hand must be main or off");
        return h.equals("off") ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
    }

    private static JsonObject state(MinecraftServer server, ServerPlayer p, JsonObject req) {
        JsonObject out = new JsonObject();
        out.addProperty("tick", server.getTickCount());
        out.addProperty("uuid", p.getUUID().toString());
        out.addProperty("name", p.getGameProfile().getName());
        out.addProperty("dimension", p.level().dimension().location().toString());
        out.addProperty("x", p.getX());
        out.addProperty("y", p.getY());
        out.addProperty("z", p.getZ());
        out.addProperty("yaw", p.getYRot());
        out.addProperty("pitch", p.getXRot());
        out.addProperty("health", p.getHealth());
        out.addProperty("food", p.getFoodData().getFoodLevel());
        out.add("effects", effects(p));
        out.addProperty("gameMode", p.gameMode.getGameModeForPlayer().getName());
        out.addProperty("selectedSlot", p.getInventory().selected);
        out.add("mainHand", stack(p.getMainHandItem()));
        out.add("offHand", stack(p.getOffhandItem()));
        JsonArray hotbar = new JsonArray();
        for (int i = 0; i < 9; i++) hotbar.add(stack(p.getInventory().getItem(i)));
        out.add("hotbar", hotbar);
        JsonArray armor = new JsonArray();
        for (ItemStack s : p.getArmorSlots()) armor.add(stack(s));
        out.add("armor", armor);
        BlockPos pos = p.blockPosition();
        out.addProperty("block", BuiltInRegistries.BLOCK.getKey(p.level().getBlockState(pos).getBlock()).toString());
        out.add("blockBelow", block(p.level(), pos.below()));
        double radius = req.has("radius") ? req.get("radius").getAsDouble() : 8.0D;
        String typeFilter = req.has("type") ? req.get("type").getAsString() : "";
        String tagFilter = req.has("tag") ? req.get("tag").getAsString() : "";
        AABB box = p.getBoundingBox().inflate(radius);
        JsonArray entities = new JsonArray();
        int count = 0;
        // ServerLevel#getAllEntities enumerates the whole loaded level. The old
        // player-AABB getEntities path intermittently omitted an alive real maid
        // that was moving/following (vanilla selector and ledger still had her).
        // Union both server enumeration views. getAllEntities can miss a
        // transient projection, while AABB getEntities previously missed a
        // moving real maid. Neither source alone is authoritative; UUID
        // de-duplication keeps exactly one row per loaded entity.
        java.util.List<Entity> candidates = new java.util.ArrayList<>();
        if (p.level() instanceof ServerLevel sl) for (Entity e : sl.getAllEntities()) candidates.add(e);
        for (Entity e : p.level().getEntities(p, box, e -> true)) candidates.add(e);
        java.util.Set<java.util.UUID> seen = new java.util.HashSet<>();
        for (Entity candidate : candidates) {
            if (!seen.add(candidate.getUUID())) continue;
            if (candidate.isRemoved() || !box.intersects(candidate.getBoundingBox())) continue;
            if (!typeFilter.isEmpty() && !BuiltInRegistries.ENTITY_TYPE.getKey(candidate.getType()).toString().equals(typeFilter)) continue;
            if (!tagFilter.isEmpty() && !candidate.getTags().contains(tagFilter)) continue;
            if (count++ >= 100) break;
            entities.add(entity(candidate));
        }
        out.add("entities", entities);
        out.addProperty("entityCount", entities.size());
        return out;
    }

    private static JsonObject block(net.minecraft.world.level.Level level, BlockPos pos) {
        JsonObject o = new JsonObject();
        o.addProperty("x", pos.getX());
        o.addProperty("y", pos.getY());
        o.addProperty("z", pos.getZ());
        o.addProperty("id", BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString());
        return o;
    }

    private static JsonObject stack(ItemStack s) {
        JsonObject o = new JsonObject();
        if (s.isEmpty()) {
            o.addProperty("empty", true);
            return o;
        }
        o.addProperty("empty", false);
        o.addProperty("item", BuiltInRegistries.ITEM.getKey(s.getItem()).toString());
        o.addProperty("count", s.getCount());
        o.addProperty("hoverName", s.getHoverName().getString());
        return o;
    }

    private static JsonObject entity(Entity e) {
        JsonObject o = new JsonObject();
        o.addProperty("uuid", e.getUUID().toString());
        o.addProperty("type", BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString());
        o.addProperty("alive", e.isAlive());
        o.addProperty("removed", e.isRemoved());
        JsonArray tags = new JsonArray();
        for (String t : e.getTags()) tags.add(t);
        o.add("tags", tags);
        o.addProperty("x", e.getX());
        o.addProperty("y", e.getY());
        o.addProperty("z", e.getZ());
        o.addProperty("yaw", e.getYRot());
        o.addProperty("dimension", e.level().dimension().location().toString());
        if (e instanceof LivingEntity living) {
            o.addProperty("health", living.getHealth());
            o.addProperty("maxHealth", living.getMaxHealth());
            o.add("effects", effects(living));
            o.add("mainHand", stack(living.getMainHandItem()));
            o.add("offHand", stack(living.getOffhandItem()));
            JsonArray armor = new JsonArray();
            for (ItemStack s : living.getArmorSlots()) armor.add(stack(s));
            o.add("armor", armor);
        }
        if (e instanceof TamableAnimal tame) {
            UUID owner = tame.getOwnerUUID();
            if (owner != null) o.addProperty("owner", owner.toString());
        }
        addMaidState(e, o);
        return o;
    }

    /** Optional soft reflection for TLM maids; TermBridge has no compile-time TLM dependency. */
    private static void addMaidState(Entity e, JsonObject o) {
        try {
            Class<?> maidClass = Class.forName("com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid");
            if (!maidClass.isInstance(e)) return;
            Object task = maidClass.getMethod("getTask").invoke(e);
            if (task != null) {
                Object uid = task.getClass().getMethod("getUid").invoke(task);
                o.addProperty("maidTask", String.valueOf(uid));
                o.addProperty("maidTaskClass", task.getClass().getName());
            }
            Object schedule = maidClass.getMethod("getSchedule").invoke(e);
            if (schedule != null) o.addProperty("maidSchedule", String.valueOf(schedule));
            o.addProperty("maidHomeMode", (Boolean) maidClass.getMethod("isHomeModeEnable").invoke(e));
            o.addProperty("maidPickup", (Boolean) maidClass.getMethod("isPickup").invoke(e));
            Object brain = maidClass.getMethod("getBrain").invoke(e);
            if (brain != null) {
                Object active = brain.getClass().getMethod("getActiveActivities").invoke(brain);
                if (active instanceof Collection<?> col) {
                    JsonArray arr = new JsonArray();
                    for (Object a : col) arr.add(String.valueOf(a));
                    o.add("brainActivities", arr);
                }
                Object nonCore = brain.getClass().getMethod("getActiveNonCoreActivity").invoke(brain);
                if (nonCore instanceof java.util.Optional<?> opt && opt.isPresent()) {
                    o.addProperty("nonCoreActivity", String.valueOf(opt.get()));
                }
            }
            o.addProperty("sleeping", Boolean.TRUE.equals(maidClass.getMethod("isSleeping").invoke(e)));
            o.addProperty("passenger", e.isPassenger());
            o.addProperty("guardActive", e.getPersistentData().getBoolean("maidguard_active"));
            Object target = maidClass.getMethod("getTarget").invoke(e);
            if (target instanceof Entity te) {
                o.addProperty("targetUuid", te.getUUID().toString());
                o.addProperty("targetType", BuiltInRegistries.ENTITY_TYPE.getKey(te.getType()).toString());
            }
        } catch (Throwable ignored) {
            // Not a TLM maid on this runtime, or an API moved: generic state still returned.
        }
    }

    /** Enumerates registered TLM IMaidTask instances (including addon-provided tasks). */
    private static JsonObject maidTasks() throws Exception {
        Class<?> tm = Class.forName("com.github.tartaricacid.touhoulittlemaid.entity.task.TaskManager");
        Object result = tm.getMethod("getTaskIndex").invoke(null);
        if (!(result instanceof Collection<?> list)) throw new IllegalStateException("TaskManager.getTaskIndex did not return collection");
        JsonArray tasks = new JsonArray();
        for (Object task : list) {
            JsonObject t = new JsonObject();
            Object uid = task.getClass().getMethod("getUid").invoke(task);
            t.addProperty("uid", String.valueOf(uid));
            t.addProperty("class", task.getClass().getName());
            tasks.add(t);
        }
        JsonObject out = new JsonObject();
        out.addProperty("count", tasks.size());
        out.add("tasks", tasks);
        return out;
    }

    private static Object findMaid(MinecraftServer server, JsonObject req) throws Exception {
        UUID id = UUID.fromString(req.get("uuid").getAsString());
        Class<?> maidClass = Class.forName("com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid");
        for (ServerLevel level : server.getAllLevels()) {
            Entity e = level.getEntity(id);
            if (e != null && maidClass.isInstance(e)) return e;
        }
        throw new IllegalArgumentException("maid not found in loaded levels: " + id);
    }

    private static JsonObject setMaidTask(MinecraftServer server, JsonObject req) throws Exception {
        String uid = req.get("task").getAsString();
        Object maid = findMaid(server, req);
        Class<?> tm = Class.forName("com.github.tartaricacid.touhoulittlemaid.entity.task.TaskManager");
        Object opt = tm.getMethod("findTask", ResourceLocation.class).invoke(null, ResourceLocation.parse(uid));
        if (!(opt instanceof java.util.Optional<?> optional) || optional.isEmpty()) {
            throw new IllegalArgumentException("unknown task uid: " + uid);
        }
        Object task = optional.get();
        Class<?> taskInterface = Class.forName("com.github.tartaricacid.touhoulittlemaid.api.task.IMaidTask");
        maid.getClass().getMethod("setTask", taskInterface).invoke(maid, task);
        JsonObject out = new JsonObject();
        out.addProperty("task", uid);
        return out;
    }

    private static JsonObject setMaidSchedule(MinecraftServer server, JsonObject req) throws Exception {
        String name = req.get("schedule").getAsString().toUpperCase(Locale.ROOT);
        Object maid = findMaid(server, req);
        Class<?> scheduleClass = Class.forName("com.github.tartaricacid.touhoulittlemaid.entity.ai.brain.MaidSchedule");
        @SuppressWarnings({"unchecked", "rawtypes"})
        Object schedule = Enum.valueOf((Class<? extends Enum>) scheduleClass, name);
        maid.getClass().getMethod("setSchedule", scheduleClass).invoke(maid, schedule);
        JsonObject out = new JsonObject();
        out.addProperty("schedule", name);
        return out;
    }

    private static JsonObject setMaidHome(MinecraftServer server, JsonObject req) throws Exception {
        boolean enabled = req.get("enabled").getAsBoolean();
        Object maid = findMaid(server, req);
        maid.getClass().getMethod("setHomeModeEnable", boolean.class).invoke(maid, enabled);
        JsonObject out = new JsonObject();
        out.addProperty("homeMode", enabled);
        return out;
    }

    private static JsonArray effects(LivingEntity living) {
        JsonArray out = new JsonArray();
        for (MobEffectInstance effect : living.getActiveEffects()) {
            Holder<MobEffect> holder = effect.getEffect();
            JsonObject o = new JsonObject();
            o.addProperty("effect", BuiltInRegistries.MOB_EFFECT.getKey(holder.value()).toString());
            o.addProperty("duration", effect.getDuration());
            o.addProperty("amplifier", effect.getAmplifier());
            out.add(o);
        }
        return out;
    }

    private static ServerPlayer player(MinecraftServer server) {
        return server.getPlayerList().getPlayers().get(0);
    }

    private static JsonObject useBlock(ServerPlayer player, ServerLevel level, JsonObject req) {
        BlockPos pos = new BlockPos(req.get("x").getAsInt(), req.get("y").getAsInt(), req.get("z").getAsInt());
        Direction face = req.has("face") ? Direction.byName(req.get("face").getAsString()) : Direction.UP;
        if (face == null) face = Direction.UP;
        InteractionHand hand = hand(req);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), face, pos, false);
        InteractionResult result = player.gameMode.useItemOn(player, level, player.getItemInHand(hand), hand, hit);
        JsonObject out = new JsonObject();
        out.addProperty("consumesAction", result.consumesAction());
        out.addProperty("result", result.toString());
        out.addProperty("selectedAfter", player.getInventory().selected);
        out.addProperty("mainHandAfter", stack(player.getMainHandItem()).toString());
        return out;
    }

    private static JsonObject useItem(ServerPlayer player, ServerLevel level, JsonObject req) {
        InteractionHand hand = hand(req);
        InteractionResult result = player.gameMode.useItem(player, level, player.getItemInHand(hand), hand);
        JsonObject out = new JsonObject();
        out.addProperty("consumesAction", result.consumesAction());
        out.addProperty("result", result.toString());
        out.addProperty("mainHandAfter", stack(player.getMainHandItem()).toString());
        out.addProperty("offHandAfter", stack(player.getOffhandItem()).toString());
        return out;
    }

    private static Entity target(ServerPlayer player, JsonObject req) {
        UUID id = UUID.fromString(req.get("uuid").getAsString());
        Entity e = player.serverLevel().getEntity(id);
        if (e == null) throw new IllegalArgumentException("entity not found in player's level: " + id);
        if (!player.hasLineOfSight(e) && req.has("requireLineOfSight") && req.get("requireLineOfSight").getAsBoolean()) {
            throw new IllegalArgumentException("entity not visible");
        }
        return e;
    }

    private static JsonObject useEntity(ServerPlayer player, JsonObject req) {
        Entity e = target(player, req);
        InteractionHand hand = hand(req);
        InteractionResult result = player.interactOn(e, hand);
        JsonObject out = new JsonObject();
        out.addProperty("consumesAction", result.consumesAction());
        out.addProperty("result", result.toString());
        return out;
    }

    private static JsonObject attack(ServerPlayer player, JsonObject req) {
        Entity e = target(player, req);
        player.attack(e);
        JsonObject out = new JsonObject();
        out.addProperty("attacked", true);
        if (e instanceof LivingEntity living) out.addProperty("targetHealthAfter", living.getHealth());
        return out;
    }

    private static JsonObject selectSlot(ServerPlayer player, JsonObject req) {
        int slot = req.get("slot").getAsInt();
        if (slot < 0 || slot > 8) throw new IllegalArgumentException("slot must be 0..8");
        player.getInventory().selected = slot;
        JsonObject out = new JsonObject();
        out.addProperty("selectedSlot", player.getInventory().selected);
        out.add("mainHand", stack(player.getMainHandItem()));
        return out;
    }

    private static JsonObject lookAt(ServerPlayer player, JsonObject req) {
        double x = req.has("x") ? req.get("x").getAsDouble() : player.getX();
        double y = req.has("y") ? req.get("y").getAsDouble() : player.getEyeY();
        double z = req.has("z") ? req.get("z").getAsDouble() : player.getZ();
        Vec3 d = new Vec3(x - player.getX(), y - player.getEyeY(), z - player.getZ());
        double horiz = Math.sqrt(d.x * d.x + d.z * d.z);
        float yaw = (float) (Math.toDegrees(Math.atan2(d.z, d.x))) - 90.0F;
        float pitch = (float) (-Math.toDegrees(Math.atan2(d.y, horiz)));
        player.connection.teleport(player.getX(), player.getY(), player.getZ(), yaw, pitch);
        JsonObject out = new JsonObject();
        out.addProperty("yaw", yaw);
        out.addProperty("pitch", pitch);
        return out;
    }

    private static synchronized void respond(boolean ok, String id, String action, JsonElement data, String error) {
        try {
            Path dir = FMLPaths.CONFIGDIR.get().resolve("termbridge");
            Files.createDirectories(dir);
            JsonObject out = new JsonObject();
            out.addProperty("id", id);
            out.addProperty("action", action);
            out.addProperty("ok", ok);
            if (data != null) out.add("data", data);
            if (error != null) out.addProperty("error", error);
            Path target = dir.resolve("agent-response.json");
            Path tmp = dir.resolve("agent-response.json.tmp");
            Files.writeString(tmp, GSON.toJson(out), StandardCharsets.UTF_8);
            // Windows: a client polling the response can briefly hold it open,
            // making the atomic rename fail with AccessDeniedException. Retry
            // instead of losing the completed action's response.
            for (int attempt = 0; ; attempt++) {
                try {
                    Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                    break;
                } catch (java.nio.file.FileSystemException busy) {
                    if (attempt >= 24) throw busy;
                    Thread.sleep(10);
                }
            }
        } catch (Throwable t) {
            LOGGER.warn("[termbridge] agent response write failed", t);
        }
    }
}
