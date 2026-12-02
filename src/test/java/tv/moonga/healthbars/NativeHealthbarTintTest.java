package tv.moonga.healthbars;

import java.awt.Rectangle;
import java.util.Arrays;
import net.runelite.api.BufferProvider;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class NativeHealthbarTintTest {
    private static final int W = 160, H = 120, X = 65, Y = 77, SCALE = 30;
    private final int[] pixels = new int[W * H];
    private final BufferProvider buffer = buffer(pixels);
    private final HealthbarRules.Colors colors = new HealthbarRules.Colors(0x0088ff, 0xaa44ff);

    private BufferProvider buffer(int[] data) {
        BufferProvider result = mock(BufferProvider.class);
        when(result.getWidth()).thenReturn(W);
        when(result.getHeight()).thenReturn(H);
        when(result.getPixels()).thenReturn(data);
        return result;
    }

    private NativeHealthbarTint capture() {
        return NativeHealthbarTint.capture(buffer, new Rectangle(0, 0, W, H), 80, 80, SCALE, colors);
    }

    private void draw(int x, int y, int green, int height) {
        for (int dy = 0; dy < height; dy++)
            for (int dx = 0; dx < SCALE; dx++)
                pixels[(y + dy) * W + x + dx] = 0xff000000 | (dx < green ? 0x00ff00 : 0xff0000);
    }

    @Test public void consecutiveFramesWithNativeProjectionRoundingNeverShowDefaultColors() {
        // Previously, every frame whose native x differed by one pixel was skipped entirely.
        for (int frame = 0; frame < 60; frame++) {
            Arrays.fill(pixels, 0xff334455);
            int shift = frame % 5 - 2;
            int green = frame % (SCALE + 1);
            NativeHealthbarTint tint = capture();
            draw(X + shift, Y, green, 5);
            tint.finish(buffer);
            for (int y = 0; y < H; y++)
                for (int x = 0; x < W; x++) {
                    int expected = y >= Y && y < Y + 5 && x >= X + shift && x < X + shift + SCALE
                        ? 0xff000000 | (x - X - shift < green ? colors.remaining : colors.missing) : 0xff334455;
                    assertEquals("Frame " + frame + " at " + x + "," + y, expected, pixels[y * W + x]);
                }
        }
    }

    @Test public void projectionToleranceDoesNotTintPreviouslyDrawnNeighbourBars() {
        for (int shift = -2; shift <= 2; shift++) {
            Arrays.fill(pixels, 0xff334455);
            draw(X + shift, Y, 20, 5);
            NativeHealthbarTint tint = capture();
            int[] original = pixels.clone();
            tint.finish(buffer);
            assertArrayEquals(original, pixels);
        }
    }

    @Test public void recolorsNativeBarAtEveryHealthLevelAndPreservesOtherPixels() {
        for (int green : new int[]{0, 1, 15, 29, 30}) {
            Arrays.fill(pixels, 0xff334455);
            NativeHealthbarTint tint = capture();
            draw(X, Y, green, 5);
            tint.finish(buffer);
            for (int y = 0; y < H; y++)
                for (int x = 0; x < W; x++) {
                    int expected = y >= Y && y < Y + 5 && x >= X && x < X + SCALE
                        ? 0xff000000 | (x - X < green ? colors.remaining : colors.missing) : 0xff334455;
                    assertEquals(expected, pixels[y * W + x]);
                }
        }
    }

    @Test public void doesNotChangePreexistingBarOfAnotherActor() {
        draw(X, Y, 20, 5);
        NativeHealthbarTint tint = capture();
        int[] original = pixels.clone();
        tint.finish(buffer);
        assertArrayEquals(original, pixels);
    }

    @Test public void ignoresTextSpritesAndBarsOutsideActorColumn() {
        NativeHealthbarTint tint = capture();
        draw(X, Y, 20, 4); // Text-like shape, not a 5px healthbar.
        draw(10, 20, 15, 5); // Another actor.
        int[] original = pixels.clone();
        tint.finish(buffer);
        assertArrayEquals(original, pixels);
    }

    @Test public void bufferReplacementOrClippingCannotRecolorUnrelatedUi() {
        NativeHealthbarTint tint = capture();
        draw(X, Y, 20, 5);
        int[] original = pixels.clone();
        tint.finish(buffer(pixels));
        assertArrayEquals(original, pixels);
        assertNull(NativeHealthbarTint.capture(buffer, new Rectangle(70, 0, 90, H), 80, 80, SCALE, colors));
        assertNull(NativeHealthbarTint.capture(buffer, new Rectangle(0, 0, W, H), 80, 80, 1000, colors));
    }
}
