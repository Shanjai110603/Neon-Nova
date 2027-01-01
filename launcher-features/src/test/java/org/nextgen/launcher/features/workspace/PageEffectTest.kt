package org.nextgen.launcher.features.workspace

import org.junit.Assert.assertEquals
import org.junit.Test

class PageEffectTest {
    /** Dragging and tapping rely on the settled page being exactly where the grid says it is. */
    @Test
    fun settledPageIsNeverTransformed() {
        for (effect in PageEffect.entries) {
            val pose = effect.pose(0f)
            assertEquals(effect.name, 1f, pose.alpha, 0f)
            assertEquals(effect.name, 1f, pose.scale, 0f)
            assertEquals(effect.name, 0f, pose.shift, 0f)
            assertEquals(effect.name, 0f, pose.rotation, 0f)
        }
    }

    @Test
    fun unknownNameFallsBackToSlide() = assertEquals(PageEffect.SLIDE, PageEffect.of("gone"))
}
