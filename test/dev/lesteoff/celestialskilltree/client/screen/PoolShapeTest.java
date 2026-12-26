package dev.lesteoff.celestialskilltree.client.screen;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PoolShapeTest {
    @Test
    void theLoopHasSixtyFramesOfNinetyMillis() {
        assertEquals(0, PoolShape.frame(0));
        assertEquals(1, PoolShape.frame(90));
        assertEquals(0, PoolShape.frame(5400));
    }

    @ParameterizedTest
    @EnumSource
    void theSheetHoldsEveryFrame(PoolShape shape) throws IOException {
        BufferedImage sheet = ImageIO.read(PoolShapeTest.class.getResource("/assets/celestialskilltree/textures/gui/summoner/" + shape.sheet() + ".png"));
        assertEquals(shape.frameWidth() * PoolShape.COLUMNS, sheet.getWidth());
        assertEquals(shape.frameHeight() * PoolShape.LINES, sheet.getHeight());
    }
}
