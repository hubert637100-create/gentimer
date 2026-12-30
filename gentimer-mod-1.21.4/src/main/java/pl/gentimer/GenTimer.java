package pl.gentimer;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.registry.Registries;
import net.minecraft.scoreboard.*;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import org.lwjgl.glfw.GLFW;
import java.util.regex.*;

public class GenTimer implements ClientModInitializer {
    static Store store;
    static boolean dirty;
    private static final Pattern CHANNEL = Pattern.compile(
        "(?<!\\p{L})(?:ch|kanał|kanal|channel)\\s*[:#\\-]?\\s*(\\d{1,3})",
        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern KEYWORD = Pattern.compile(
        "generator|odnow|odnawia|respawn|resp|odrodz|regener",
        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private static String channel = "1";
    private static Store.Gen lastHit;
    private static long lastHitAt, joinedAt;
    private static int ticks;

    @Override
    public void onInitializeClient() {
        store = Store.load();
        KeyBinding mark = key("mark", GLFW.GLFW_KEY_G);
        KeyBinding toggle = key("toggle", GLFW.GLFW_KEY_H);
        KeyBinding menu = key("menu", GLFW.GLFW_KEY_J);

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (toggle.wasPressed()) {
                store.enabled = !store.enabled;
                dirty = true;
                say(mc, "Licznik: " + (store.enabled ? "WŁĄCZONY" : "WYŁĄCZONY"));
            }
            while (menu.wasPressed()) mc.setScreen(new MenuScreen());
            while (mark.wasPressed()) if (store.enabled) toggleMark(mc);
            tick(mc);
        });

        AttackBlockCallback.EVENT.register((player, world, hand, pos, side) -> {
            if (world.isClient && store.enabled) {
                Store.Gen g = find(MinecraftClient.getInstance(), pos);
                if (g != null) { lastHit = g; lastHitAt = System.currentTimeMillis(); }
            }
            return ActionResult.PASS;
        });

        // czat i pasek nad ekwipunkiem, tylko tuż po kopaniu
        ClientReceiveMessageEvents.GAME.register((msg, overlay) -> {
            long now = System.currentTimeMillis();
            if (!store.enabled || lastHit == null || now - lastHitAt > 3000) return;
            String s = msg.getString();
            long ms = TimeParser.parse(s);
            if (ms > 0 && KEYWORD.matcher(s).find()) setTimer(lastHit, ms);
        });

        ClientPlayConnectionEvents.JOIN.register((h, s, mc) -> resetSession());
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> store.save());
        HudRenderCallback.EVENT.register((ctx, counter) -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (store.enabled && !mc.options.hudHidden && !(mc.currentScreen instanceof MenuScreen))
                Panel.draw(ctx, mc);
        });
    }

    private static KeyBinding key(String id, int code) {
        return KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.gentimer." + id, InputUtil.Type.KEYSYM, code, "category.gentimer"));
    }

    static void say(MinecraftClient mc, String s) {
        if (mc.player != null) mc.player.sendMessage(Text.literal(s), true); // tylko lokalnie
    }

    static String channel() {
        return store.manualChannel.isEmpty() ? channel : store.manualChannel;
    }

    static String server(MinecraftClient mc) {
        return mc.getCurrentServerEntry() == null ? "singleplayer" : mc.getCurrentServerEntry().address;
    }

    private static void resetSession() {
        joinedAt = System.currentTimeMillis();
        lastHit = null;
        for (Store.Gen g : store.gens) g.minedAt = 0;
    }

    private static boolean here(MinecraftClient mc, Store.Gen g) {
        return mc.world != null && g.server.equals(server(mc)) && g.channel.equals(channel())
            && g.dim.equals(mc.world.getRegistryKey().getValue().toString());
    }

    private static Store.Gen find(MinecraftClient mc, BlockPos p) {
        for (Store.Gen g : store.gens)
            if (here(mc, g) && g.x == p.getX() && g.y == p.getY() && g.z == p.getZ()) return g;
        return null;
    }

    private static void toggleMark(MinecraftClient mc) {
        if (!(mc.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            say(mc, "Spójrz na blok generatora");
            return;
        }
        BlockPos p = hit.getBlockPos();
        Store.Gen old = find(mc, p);
        if (old != null) {
            store.gens.remove(old);
            say(mc, "Usunięto generator");
        } else {
            Store.Gen g = new Store.Gen();
            g.server = server(mc);
            g.channel = channel();
            g.dim = mc.world.getRegistryKey().getValue().toString();
            g.block = id(mc.world.getBlockState(p));
            g.x = p.getX(); g.y = p.getY(); g.z = p.getZ();
            store.gens.add(g);
            say(mc, "Dodano generator (CH " + g.channel + ")");
        }
        dirty = true;
    }

    private static String id(BlockState s) {
        return Registries.BLOCK.getId(s.getBlock()).toString();
    }

    static void setTimer(Store.Gen g, long ms) {
        long now = System.currentTimeMillis();
        long end = now + ms;
        if (Math.abs(g.end - end) < 1500) return; // bez migotania przy odczycie co sekundę
        g.end = end;
        g.duration = Math.max(g.duration, ms);
        dirty = true;
    }

    private static void tick(MinecraftClient mc) {
        if (++ticks % 5 != 0) return; // 4 razy na sekundę
        long now = System.currentTimeMillis();

        for (Store.Gen g : store.gens) {
            if (g.end > 0 && now >= g.end) {
                if (store.loop && g.duration > 0) {
                    while (g.end <= now) g.end += g.duration;
                } else g.end = 0;
                dirty = true;
            }
        }

        if (mc.world == null || mc.player == null) return;
        if (ticks % 20 == 0) detectChannel(mc);
        if (dirty && ticks % 100 == 0) { store.save(); dirty = false; }
        if (!store.enabled || now - joinedAt < 3000) return;

        for (Store.Gen g : store.gens) {
            if (!here(mc, g) || !mc.world.getChunkManager().isChunkLoaded(g.x >> 4, g.z >> 4)
                    || mc.player.squaredDistanceTo(g.x, g.y, g.z) > 48 * 48) {
                g.minedAt = 0; // nie widać go, więc pomiar byłby błędny
                continue;
            }
            BlockPos p = new BlockPos(g.x, g.y, g.z);
            boolean ready = id(mc.world.getBlockState(p)).equals(g.block);

            if (!ready && g.minedAt == 0 && g == lastHit && now - lastHitAt < 10000) {
                g.minedAt = now;
                if (g.duration > 0) g.end = now + g.duration; // każde wykopanie startuje od nowa
                dirty = true;
            } else if (ready && g.minedAt > 0 && now - g.minedAt > 1500) {
                g.duration = now - g.minedAt; // zmierzony czas
                g.end = store.loop ? now + g.duration : 0;
                g.minedAt = 0;
                dirty = true;
            }
            if (ticks % 20 == 0) readHologram(mc, g);
        }
    }

    // Hologram serwera nad generatorem ma pierwszeństwo przed własnym pomiarem
    private static void readHologram(MinecraftClient mc, Store.Gen g) {
        Box box = new Box(g.x - 0.5, g.y, g.z - 0.5, g.x + 1.5, g.y + 4, g.z + 1.5);
        for (Entity e : mc.world.getOtherEntities(null, box)) {
            String text = null;
            if (e instanceof ArmorStandEntity && e.hasCustomName()) {
                text = e.getCustomName().getString();
            } else if (e instanceof DisplayEntity.TextDisplayEntity t && t.getData() != null) {
                text = t.getData().text().getString();
            }
            if (text == null) continue;
            long ms = TimeParser.parse(text);
            if (ms > 0) { setTimer(g, ms); return; }
        }
    }

    // Numer kanału z tabelki po prawej stronie ekranu
    private static void detectChannel(MinecraftClient mc) {
        Scoreboard sb = mc.world.getScoreboard();
        ScoreboardObjective obj = sb.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
        if (obj == null) return;
        StringBuilder all = new StringBuilder(obj.getDisplayName().getString());
        for (ScoreboardEntry en : sb.getScoreboardEntries(obj)) {
            Team team = sb.getScoreHolderTeam(en.owner());
            all.append('\n').append(Team.decorateName(team, en.name()).getString());
        }
        Matcher m = CHANNEL.matcher(all.toString().replaceAll("§.", ""));
        if (m.find() && !m.group(1).equals(channel)) {
            channel = m.group(1);
            resetSession();
        }
    }
}
