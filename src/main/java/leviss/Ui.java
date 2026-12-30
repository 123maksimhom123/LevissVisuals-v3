package leviss;

import net.minecraft.client.gui.GuiGraphics;

final class Ui {
    /** Global opacity used by every helper, for fade animations. */
    static float alpha = 1f;

    static int fade(int argb) {
        int a = (int) ((argb >>> 24) * Math.max(0f, Math.min(1f, alpha)));
        return a << 24 | (argb & 0xFFFFFF);
    }
    static int a(int color, float opacity) {
        return (int) (Math.max(0f, Math.min(1f, opacity)) * 255) << 24 | (color & 0xFFFFFF);
    }
    static int mix(int a, int b, float t) {
        int r = (int) ((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
        int g = (int) ((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
        int bl = (int) ((a & 255) + ((b & 255) - (a & 255)) * t);
        return (a >>> 24) << 24 | r << 16 | g << 8 | bl;
    }
    /** Frame-rate independent smoothing. */
    static float ease(float cur, float target, float dt, float speed) {
        return cur + (target - cur) * (1f - (float) Math.exp(-dt * speed));
    }
    static void rect(GuiGraphics g, int x, int y, int w, int h, int color) {
        if (w > 0 && h > 0) g.fill(x, y, x + w, y + h, fade(color));
    }
    /** Rounded rectangle with anti-aliased corners. */
    static void round(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        if (w <= 0 || h <= 0) return;
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        for (int i = 0; i < r; i++) {
            double d = r - i - 0.5;
            double in = r - Math.sqrt(r * r - d * d);
            int cut = (int) Math.ceil(in);
            int soft = a(color, (color >>> 24) / 255f * (float) (cut - in));
            for (int row : new int[]{y + i, y + h - 1 - i}) {
                rect(g, x + cut, row, w - cut * 2, 1, color);
                if (cut > 0) {
                    rect(g, x + cut - 1, row, 1, 1, soft);
                    rect(g, x + w - cut, row, 1, 1, soft);
                }
            }
        }
        rect(g, x, y + r, w, h - r * 2, color);
    }
    static void glow(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        for (int i = 6; i > 0; i--)
            round(g, x - i, y - i, w + i * 2, h + i * 2, r + i, a(color, 0.028f));
    }
    static void panel(GuiGraphics g, int x, int y, int w, int h) {
        glow(g, x, y, w, h, 6, Config.accent(0));
        round(g, x, y, w, h, 6, 0xD80F0F16);
    }
    /** Horizontal line that shifts through the accent colors. */
    static void bar(GuiGraphics g, int x, int y, int w, int h) {
        for (int i = 0; i < w; i += 3)
            rect(g, x + i, y, Math.min(3, w - i), h, Config.accent(i / 200f));
    }
}
