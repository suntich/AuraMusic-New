package com.aura.liquidglass

import org.junit.Assert.assertEquals
import org.junit.Test

class DockGesturePolicyTest {
  @Test fun physicalPositionIsMirroredFromTheStartEdge() {
    assertEquals(0f, dockFingerIndex(50f, 400f, 100f, false, 3), 0f)
    assertEquals(0f, dockFingerIndex(350f, 400f, 100f, true, 3), 0f)
    assertEquals(2.4f, dockFingerIndex(290f, 400f, 100f, false, 3), 0.001f)
    assertEquals(2.4f, dockFingerIndex(110f, 400f, 100f, true, 3), 0.001f)
  }

  @Test fun releaseChoosesTheNearestTabAndClampsEdges() {
    assertEquals(0, dockNearestTab(-30f, 3))
    assertEquals(1, dockNearestTab(1.49f, 3))
    assertEquals(2, dockNearestTab(1.5f, 3))
    assertEquals(3, dockNearestTab(40f, 3))
  }

  @Test fun transientInvalidSizesAndPositionsAreSafe() {
    assertEquals(0, dockNearestTab(Float.NaN, 3))
    assertEquals(0f, dockFingerIndex(1f, 0f, 0f, false, 3), 0f)
    assertEquals(0f, dockFingerIndex(Float.POSITIVE_INFINITY, 100f, 50f, false, 1), 0f)
  }
}
