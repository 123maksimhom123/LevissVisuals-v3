package leviss;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import leviss.Config.Mod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class Hud {
    static final long START = System.currentTimeMillis();
    static final List<Long> CLICKS = new ArrayList<>(), RCLICKS = new ArrayList<>();
    static final Map<String, int[]> BOUNDS = new LinkedHashMap<>();
    static long lastHit;
    private static long last = System.nanoTime(), toastTime;
    private static String toast = "";
    private static boolean toastOn;
    private static float dt, targetAnim, hpAnim, toastAnim, yawAnim, coolAnim;
    private static LivingEntity shown;

    static void notify(Mod m) {
        toast = m.title; toastOn = m.on; toastTime = System.currentTimeMillis();
    }

    /** Position of a draggable block, clamped to the screen. */
    private static int[] place(GuiGraphics g, String id, int x, int y, int w, int h) {
        int[] p = Config.POS.get(id);
        if (p != null) { x = p[0]; y = p[1]; }
        x = Math.max(0, Math.min(x, g.guiWidth() - w));
        y = Math.max(0, Math.min(y, g.guiHeight() - h));
        int[] b = {x, y, w, h};
        BOUNDS.put(id, b);
        return b;
    }

    private static void str(GuiGraphics g, Minecraft mc, String s, int x, int y, int c) {
        g.drawString(mc.font, s, x, y, Ui.fade(c), true);
    }

    static int count(Minecraft mc, Item item) {
        int n = 0;
        var inv = mc.player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++)
            if (inv.getItem(i).is(item)) n += inv.getItem(i).getCount();
        return n;
    }

    public static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        long now = System.nanoTime();
        dt = Math.min(0.05f, (now - last) / 1e9f);
        last = now;
        BOUNDS.clear();
        if (mc.player == null || mc.level == null || mc.options.hideGui) return;
        CLICKS.removeIf(t -> System.currentTimeMillis() - t > 1000);
        RCLICKS.removeIf(t -> System.currentTimeMillis() - t > 1000);
        int w = g.guiWidth(), h = g.guiHeight();

        screen(g, mc, w, h);
        if (Mod.WATERMARK.on) watermark(g, mc);
        info(g, mc);
        if (Mod.MODLIST.on) moduleList(g, mc, w);
        if (Mod.ARMOR.on) armor(g, mc, w, h);
        if (Mod.ITEMS.on) items(g, mc, w, h);
        if (Mod.KEYS.on) keys(g, mc, h);
        if (Mod.NEAR.on) near(g, mc, w, h);
        if (Mod.TARGETHUD.on) target(g, mc, w, h);
        if (Mod.COMPASS.on) compass(g, mc, w);
        if (Mod.NOTIFY.on) toast(g, mc, w, h);
    }

    private static void screen(GuiGraphics g, Minecraft mc, int w, int h) {
        var p = mc.player;
        int cx = w / 2, cy = h / 2;
        if (Mod.VIGNETTE.on) edges(g, w, h, 0x000000, 0.55f);
        if (Mod.LOWHP.on && p.getHealth() <= 6 && p.getHealth() > 0)
            edges(g, w, h, 0xFF1030, 0.35f + 0.25f * (float) Math.sin(System.currentTimeMillis() / 160.0));
        if (Mod.CINEMA.on) { Ui.rect(g, 0, 0, w, h / 12, 0xFF000000); Ui.rect(g, 0, h - h / 12, w, h / 12, 0xFF000000); }
        if (Mod.HOTBAR.on) { Ui.glow(g, cx - 91, h - 24, 182, 2, 1, Config.accent(0)); Ui.bar(g, cx - 91, h - 24, 182, 2); }
        if (Mod.COOLDOWN.on) {
            coolAnim = Ui.ease(coolAnim, p.getAttackStrengthScale(0f), dt, 30);
            if (coolAnim < 0.98f) {
                Ui.round(g, cx - 12, cy + 13, 24, 3, 1, 0x90000000);
                Ui.round(g, cx - 12, cy + 13, (int) (24 * coolAnim), 3, 1, Config.accent(0));
            }
        }
        if (mc.options.getCameraType().isFirstPerson() && (Mod.CROSSHAIR.on || Mod.SPIN.on)) {
            int gap = 3 + Math.round((1 - p.getAttackStrengthScale(0f)) * 5);
            g.pose().pushMatrix();
            g.pose().translate(cx, cy);
            if (Mod.SPIN.on) g.pose().rotate((System.currentTimeMillis() % 2400) / 2400f * (float) (Math.PI * 2));
            int c = Config.accent(0);
            Ui.rect(g, -gap - 5, -1, 5, 2, c); Ui.rect(g, gap, -1, 5, 2, c);
            Ui.rect(g, -1, -gap - 5, 2, 5, c); Ui.rect(g, -1, gap, 2, 5, c);
            g.pose().popMatrix();
        }
        long since = System.currentTimeMillis() - lastHit;
        if (Mod.HITMARK.on && since < 300) {
            int c = Ui.a(0xFFFFFF, 1 - since / 300f), push = (int) (since / 80);
            for (int i = 5 + push; i < 9 + push; i++)
                for (int sx = -1; sx <= 1; sx += 2)
                    for (int sy = -1; sy <= 1; sy += 2) Ui.rect(g, cx + sx * i, cy + sy * i, 1, 1, c);
        }
    }

    private static void edges(GuiGraphics g, int w, int h, int color, float strength) {
        for (int i = 0; i < 24; i++) {
            float k = 1 - i / 24f;
            int c = Ui.a(color, strength * k * k), d = i * 2;
            Ui.rect(g, d, d, w - d * 2, 2, c);
            Ui.rect(g, d, h - d - 2, w - d * 2, 2, c);
            Ui.rect(g, d, d + 2, 2, h - d * 2 - 4, c);
            Ui.rect(g, w - d - 2, d + 2, 2, h - d * 2 - 4, c);
        }
    }

    private static void watermark(GuiGraphics g, Minecraft mc) {
        var info = mc.player.connection.getPlayerInfo(mc.player.getUUID());
        String rest = "  " + mc.getFps() + " fps  |  " + (info == null ? 0 : info.getLatency()) + " ms  |  "
            + LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
        int nw = mc.font.width("LevissVisuals");
        int[] b = place(g, "watermark", 6, 6, nw + mc.font.width(rest) + 14, 18);
        Ui.panel(g, b[0], b[1], b[2], b[3]);
        Ui.bar(g, b[0] + 6, b[1], b[2] - 12, 1);
        str(g, mc, "LevissVisuals", b[0] + 7, b[1] + 5, Config.accent(0));
        str(g, mc, rest, b[0] + 7 + nw, b[1] + 5, 0xFFE4E4F0);
    }

    private static void info(GuiGraphics g, Minecraft mc) {
        var p = mc.player;
        var pos = p.blockPosition();
        List<String> l = new ArrayList<>();
        if (Mod.COORDS.on) l.add("XYZ  " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + "  " + p.getDirection().getName());
        if (Mod.BIOME.on) l.add("Biome  " + mc.level.getBiome(pos).getRegisteredName().replace("minecraft:", ""));
        if (Mod.SPEED.on) { double dx = p.getX() - p.xOld, dz = p.getZ() - p.zOld; l.add(String.format("Speed  %.1f b/s", Math.sqrt(dx * dx + dz * dz) * 20)); }
        if (Mod.LIGHT.on) l.add("Light  " + mc.level.getMaxLocalRawBrightness(pos));
        if (Mod.WORLDTIME.on) { long t = (mc.level.getDayTime() + 6000) % 24000; l.add(String.format("World  %02d:%02d", t / 1000, t % 1000 * 60 / 1000)); }
        if (Mod.SESSION.on) { long s = (System.currentTimeMillis() - START) / 1000; l.add(String.format("Session  %d:%02d", s / 60, s % 60)); }
        if (l.isEmpty()) return;
        int width = 0;
        for (String s : l) width = Math.max(width, mc.font.width(s));
        int[] b = place(g, "info", 6, 30, width + 16, l.size() * 11 + 7);
        Ui.panel(g, b[0], b[1], b[2], b[3]);
        Ui.round(g, b[0] + 3, b[1] + 4, 2, b[3] - 8, 1, Config.accent(0));
        for (int i = 0; i < l.size(); i++) str(g, mc, l.get(i), b[0] + 9, b[1] + 5 + i * 11, 0xFFE4E4F0);
    }

    private static void moduleList(GuiGraphics g, Minecraft mc, int w) {
        List<Mod> mods = new ArrayList<>(List.of(Mod.values()));
        mods.sort(Comparator.comparingInt(m -> -mc.font.width(m.title)));
        float y = 6;
        for (Mod m : mods) {
            m.list = Ui.ease(m.list, m.on && m != Mod.MODLIST ? 1 : 0, dt, 12);
            if (m.list < 0.02f) continue;
            int tw = mc.font.width(m.title), x = w - Math.round((tw + 10) * m.list);
            Ui.alpha = m.list;
            Ui.rect(g, x - 4, (int) y, tw + 12, 11, 0xA00F0F16);
            Ui.rect(g, w - 2, (int) y, 2, 11, Config.accent(y / 200));
            str(g, mc, m.title, x, (int) y + 2, Config.accent(y / 200));
            Ui.alpha = 1;
            y += 11 * m.list;
        }
    }

    private static void armor(GuiGraphics g, Minecraft mc, int w, int h) {
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        int[] b = place(g, "armor", w / 2 + 100, h - 34, 88, 30);
        Ui.panel(g, b[0], b[1], b[2], b[3]);
        for (int i = 0; i < 4; i++) {
            ItemStack s = mc.player.getItemBySlot(slots[i]);
            int x = b[0] + 5 + i * 21;
            g.renderItem(s, x, b[1] + 4);
            if (s.isDamageableItem()) {
                float f = 1 - (float) s.getDamageValue() / s.getMaxDamage();
                Ui.round(g, x, b[1] + 23, 16, 3, 1, 0xFF2A2A38);
                Ui.round(g, x, b[1] + 23, Math.max(2, (int) (16 * f)), 3, 1, Ui.mix(0xFFEF4444, 0xFF34D399, f));
            }
        }
    }

    private static void items(GuiGraphics g, Minecraft mc, int w, int h) {
        Item[] types = {Items.TOTEM_OF_UNDYING, Items.GOLDEN_APPLE, Items.ENDER_PEARL, Items.ARROW};
        int[] b = place(g, "items", w - 100, h - 34, 92, 30);
        Ui.panel(g, b[0], b[1], b[2], b[3]);
        for (int i = 0; i < 4; i++) {
            int n = count(mc, types[i]);
            if (types[i] == Items.GOLDEN_APPLE) n += count(mc, Items.ENCHANTED_GOLDEN_APPLE);
            int x = b[0] + 5 + i * 22;
            g.renderItem(new ItemStack(types[i]), x, b[1] + 3);
            g.drawCenteredString(mc.font, String.valueOf(n), x + 8, b[1] + 20, n == 0 ? 0xFF777788 : 0xFFFFFFFF);
        }
    }

    private static void keys(GuiGraphics g, Minecraft mc, int h) {
        var o = mc.options;
        int[] b = place(g, "keys", 6, h - 110, 70, 94);
        int x = b[0], y = b[1];
        key(g, mc, "w", "W", x + 24, y, 22, o.keyUp.isDown());
        key(g, mc, "a", "A", x, y + 24, 22, o.keyLeft.isDown());
        key(g, mc, "s", "S", x + 24, y + 24, 22, o.keyDown.isDown());
        key(g, mc, "d", "D", x + 48, y + 24, 22, o.keyRight.isDown());
        key(g, mc, "l", "L " + CLICKS.size(), x, y + 48, 34, o.keyAttack.isDown());
        key(g, mc, "r", "R " + RCLICKS.size(), x + 36, y + 48, 34, o.keyUse.isDown());
        key(g, mc, "j", "SPACE", x, y + 72, 70, o.keyJump.isDown());
    }

    private static final Map<String, Float> PRESS = new HashMap<>();

    private static void key(GuiGraphics g, Minecraft mc, String id, String label, int x, int y, int w, boolean down) {
        float a = Ui.ease(PRESS.getOrDefault(id, 0f), down ? 1 : 0, dt, 22);
        PRESS.put(id, a);
        Ui.round(g, x, y, w, 22, 5, Ui.mix(0xC00F0F16, Config.accent(x / 100f), a));
        g.drawCenteredString(mc.font, label, x + w / 2, y + 7, 0xFFFFFFFF);
    }

    private static void near(GuiGraphics g, Minecraft mc, int w, int h) {
        var p = mc.player;
        var near = mc.level.players().stream()
            .filter(o -> o != p && !o.isSpectator() && !o.isInvisible() && p.distanceTo(o) <= 80)
            .sorted((x, y) -> Float.compare(p.distanceTo(x), p.distanceTo(y)))
            .limit(5).toList();
        if (near.isEmpty()) return;
        int[] b = place(g, "near", w - 146, h / 2 - 40, 140, 20 + near.size() * 12);
        Ui.panel(g, b[0], b[1], b[2], b[3]);
        str(g, mc, "Near", b[0] + 7, b[1] + 6, Config.accent(0));
        String arrows = "\u2191\u2197\u2192\u2198\u2193\u2199\u2190\u2196";
        for (int i = 0; i < near.size(); i++) {
            var o = near.get(i);
            float yaw = (float) Math.toDegrees(Math.atan2(-(o.getX() - p.getX()), o.getZ() - p.getZ()));
            int dir = Math.floorMod(Math.round(Mth.wrapDegrees(yaw - p.getYRot()) / 45), 8);
            str(g, mc, arrows.charAt(dir) + " " + mc.font.plainSubstrByWidth(o.getName().getString(), 80)
                + " " + (int) p.distanceTo(o) + "m", b[0] + 7, b[1] + 18 + i * 12, 0xFFFFFFFF);
        }
    }

    private static void target(GuiGraphics g, Minecraft mc, int w, int h) {
        LivingEntity t = World.target();
        if (mc.screen instanceof HudEditor) t = mc.player;
        if (t != null) { if (t != shown) hpAnim = t.getHealth(); shown = t; }
        targetAnim = Ui.ease(targetAnim, t != null ? 1 : 0, dt, 12);
        if (shown == null || targetAnim < 0.03f) return;
        int[] b = place(g, "target", w / 2 + 20, h / 2 + 20, 130, 38);
        hpAnim = Ui.ease(hpAnim, shown.getHealth(), dt, 8);
        float max = Math.max(1, shown.getMaxHealth());
        Ui.alpha = targetAnim;
        int y = b[1] + Math.round((1 - targetAnim) * 8);
        Ui.panel(g, b[0], y, b[2], b[3]);
        str(g, mc, mc.font.plainSubstrByWidth(shown.getName().getString(), 115), b[0] + 8, y + 6, 0xFFFFFFFF);
        str(g, mc, String.format("%.1f HP  %dm", shown.getHealth(), (int) mc.player.distanceTo(shown)), b[0] + 8, y + 17, 0xFFAAAAC0);
        Ui.round(g, b[0] + 8, y + 29, 114, 4, 2, 0xFF2A2A38);
        Ui.round(g, b[0] + 8, y + 29, (int) (114 * Math.min(1, hpAnim / max)), 4, 2, 0xFFFFD0D0);
        Ui.round(g, b[0] + 8, y + 29, (int) (114 * Math.min(1, shown.getHealth() / max)), 4, 2, Config.accent(0));
        Ui.alpha = 1;
    }

    private static void compass(GuiGraphics g, Minecraft mc, int w) {
        yawAnim += Mth.wrapDegrees(mc.player.getYRot() - yawAnim) * (1 - (float) Math.exp(-dt * 18));
        int[] b = place(g, "compass", w / 2 - 90, 4, 180, 18);
        Ui.panel(g, b[0], b[1], b[2], b[3]);
        String[] dirs = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
        for (int deg = 0; deg < 360; deg += 15) {
            float rel = Mth.wrapDegrees(deg - yawAnim);
            if (Math.abs(rel) > 88) continue;
            int x = b[0] + 90 + Math.round(rel);
            Ui.alpha = 1 - Math.abs(rel) / 100f;
            if (deg % 45 == 0) g.drawCenteredString(mc.font, dirs[deg / 45], x, b[1] + 5, Ui.fade(0xFFFFFFFF));
            else Ui.rect(g, x, b[1] + 7, 1, 4, 0xFF777790);
            Ui.alpha = 1;
        }
        Ui.rect(g, b[0] + 89, b[1] + 15, 3, 3, Config.accent(0));
    }

    private static void toast(GuiGraphics g, Minecraft mc, int w, int h) {
        long age = System.currentTimeMillis() - toastTime;
        toastAnim = Ui.ease(toastAnim, age < 1800 ? 1 : 0, dt, 12);
        if (toastAnim < 0.02f) return;
        String s = toast + (toastOn ? " увімкнено" : " вимкнено");
        int tw = mc.font.width(s) + 22, x = w - Math.round((tw + 8) * toastAnim), y = h - 64;
        Ui.panel(g, x, y, tw, 22);
        Ui.round(g, x + 6, y + 8, 6, 6, 3, toastOn ? 0xFF34D399 : 0xFFEF4444);
        str(g, mc, s, x + 16, y + 7, 0xFFFFFFFF);
    }
}
