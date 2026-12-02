package tv.moonga.healthbars;

import java.awt.Rectangle;
import net.runelite.api.BufferProvider;

/** Brackets one actor's native UI draw. Never guesses or synthesizes an HP value. */
final class NativeHealthbarTint {
    private static final int GREEN = 0x00ff00, RED = 0xff0000, HEIGHT = 5;
    // Native overhead projection and the GPU API round differently near pixel boundaries.
    private static final int PROJECTION_MARGIN = 2;
    private final BufferProvider buffer;
    private final int[] pixels, before;
    private final int stride, x, expectedX, top, bottom, width, captureWidth;
    private final HealthbarRules.Colors colors;

    private NativeHealthbarTint(BufferProvider buffer, Rectangle viewport, int centerX, int centerY,
                               int width, HealthbarRules.Colors colors) {
        this.buffer = buffer;
        this.pixels = buffer.getPixels();
        this.stride = buffer.getWidth();
        this.width = width;
        this.colors = colors;
        expectedX = centerX - width / 2;
        x = Math.max(Math.max(0, viewport.x), expectedX - PROJECTION_MARGIN);
        int right = Math.min(Math.min(stride, viewport.x + viewport.width), expectedX + width + PROJECTION_MARGIN);
        captureWidth = right - x;
        top = Math.max(viewport.y, Math.max(0, centerY - 80));
        bottom = Math.min(buffer.getHeight(), Math.min(viewport.y + viewport.height, centerY + 10));
        before = new int[Math.max(0, bottom - top) * captureWidth];
        for (int y = top; y < bottom; y++)
            System.arraycopy(pixels, y * stride + x, before, (y - top) * captureWidth, captureWidth);
    }

    static NativeHealthbarTint capture(BufferProvider buffer, Rectangle viewport, int centerX, int centerY,
                                      int width, HealthbarRules.Colors colors) {
        if (buffer == null || width < 10 || width > 250 || buffer.getPixels() == null) return null;
        int left = centerX - width / 2;
        // Partially clipped bars are left untouched rather than recoloring UI outside the viewport.
        if (left < Math.max(0, viewport.x) || left + width > Math.min(buffer.getWidth(), viewport.x + viewport.width)
            || (long) buffer.getWidth() * buffer.getHeight() > buffer.getPixels().length) return null;
        return new NativeHealthbarTint(buffer, viewport, centerX, centerY, width, colors);
    }

    void finish(BufferProvider current) {
        if (current != buffer || current.getPixels() != pixels || current.getWidth() != stride) return;
        for (int y = top; y <= bottom - HEIGHT; y++) {
            // Prefer the projected column; only fall back to its immediate neighbours.
            boolean tinted = false;
            for (int distance = 0; distance <= PROJECTION_MARGIN && !tinted; distance++) {
                tinted = tint(y, expectedX - distance);
                if (!tinted && distance != 0) tinted = tint(y, expectedX + distance);
            }
            if (tinted) y += HEIGHT - 1;
        }
    }

    private boolean tint(int y, int left) {
        if (left < x || left + width > x + captureWidth) return false;
        int green = 0;
        while (green < width && rgb(pixels[y * stride + left + green]) == GREEN) green++;
        boolean valid = true, changed = false;
        for (int dy = 0; dy < HEIGHT && valid; dy++) {
            for (int dx = 0; dx < width; dx++) {
                int offset = (y + dy) * stride + left + dx;
                int expected = dx < green ? GREEN : RED;
                if (rgb(pixels[offset]) != expected) { valid = false; break; }
                if (pixels[offset] != before[(y + dy - top) * captureWidth + left - x + dx]) changed = true;
            }
        }
        if (!valid || !changed) return false;
        // Only a freshly drawn, solid 5px standard bar is eligible. Sprites/text are untouched.
        for (int dy = 0; dy < HEIGHT; dy++)
            for (int dx = 0; dx < width; dx++) {
                int offset = (y + dy) * stride + left + dx;
                pixels[offset] = (pixels[offset] & 0xff000000) | (dx < green ? colors.remaining : colors.missing);
            }
        return true;
    }

    private static int rgb(int color) { return color & 0xffffff; }
}
