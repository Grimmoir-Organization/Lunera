package org.grimmoir.lunera.ui.screens.settings;

import androidx.compose.ui.graphics.GraphicsLayerScope;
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
}
