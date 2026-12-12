package org.grimmoir.lunera.ui.screens.settings;

import androidx.compose.ui.graphics.GraphicsLayerScope;
import androidx.compose.ui.geometry.Rect;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.*;

public class MediaFrameTest {
    @Test public void invalidBackupFramesAreIgnored() {
        for (String raw : new String[]{"", "0,0,0,1,1,Infinity", "2,-0.1,0,1,1,1",
                "1,0,0,0.01,1,1", "4,0,0,1,1,1", "0,NaN,0,1,1,1"}) {
            assertNull(raw, MediaFrame.Companion.parse(raw));
        }
    }

    @Test public void rotatedFramesCoverTheViewport() {
        Map<String, Float> values = new HashMap<>();
        GraphicsLayerScope layer = (GraphicsLayerScope) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[]{GraphicsLayerScope.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if (name.startsWith("getSize")) {
                        // Compose packs a 400 x 800 Size into one long.
                        return ((long) Float.floatToRawIntBits(400) << 32) | Float.floatToRawIntBits(800);
                    }
                    if (name.startsWith("set")) values.put(name, (Float) args[0]);
                    return null;
                });
        for (int turns = 0; turns < 4; turns++) {
            boolean sideways = turns % 2 == 1;
            for (String crop : new String[]{"0,0,1,1", "0.4,0.2,0.85,0.8", "0,0,0.3,0.2", "0.25,0.3,1,1"}) {
                MediaFrame frame = MediaFrame.Companion.parse(turns + "," + crop + "," + (sideways ? 0.625 : 1.6));
                assertNotNull(frame);
                assertEquals(frame, MediaFrame.Companion.parse(frame.encode()));
                BackgroundCropDialogKt.frameMedia(layer, frame, 1f, 1f);
                float x = 400 * values.get("setScaleX");
                float y = 800 * values.get("setScaleY");
                assertEquals(turns * 90f, values.get("setRotationZ"), .001f);
                assertTrue((sideways ? y : x) + .01 >= 400 + 2 * Math.abs(values.get("setTranslationX")));
                assertTrue((sideways ? x : y) + .01 >= 800 + 2 * Math.abs(values.get("setTranslationY")));
            }
        }
    }

    @Test public void bannerPreviewMatchesSavedSliceAtEveryOrientation() {
        Rect selection = new Rect(.07f, .26f, .92f, .74f);
        for (float aspect : new float[]{.45f, 1f, 1.78f, 3f, 6f}) {
            Rect slice = BackgroundCropDialogKt.visibleFrame(selection, aspect, 3f);
            assertEquals(3f, slice.getWidth() * aspect / slice.getHeight(), .0001f);
            assertEquals(selection.getLeft() + selection.getRight(), slice.getLeft() + slice.getRight(), .0001f);
            assertEquals(selection.getTop() + selection.getBottom(), slice.getTop() + slice.getBottom(), .0001f);
            assertTrue(slice.getLeft() >= selection.getLeft() && slice.getTop() >= selection.getTop());
            assertTrue(slice.getRight() <= selection.getRight() + .0001f && slice.getBottom() <= selection.getBottom() + .0001f);
        }
    }

    @Test public void fullWidthCropKeepsChosenVerticalPosition() {
        Rect slice = BackgroundCropDialogKt.visibleFrame(new Rect(0f, .1f, 1f, .3f), .6f, 3f);
        assertEquals(.1f, slice.getTop(), .0001f);
        assertEquals(.3f, slice.getBottom(), .0001f);
        assertEquals(1f, slice.getWidth(), .0001f);
    }
}
