package com.example

import org.junit.Assert.*
import org.junit.Test

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun featureRegistry_containsOver1000RealFeatures() {
    val allFeatures = com.example.core.features.FeatureRegistry.getAllFeatures()
    assertTrue("Features count should exceed 1000", allFeatures.size >= 1000)

    val counts = com.example.core.features.FeatureRegistry.getCategoryCounts()
    assertTrue(counts.containsKey("Home Screen"))
    assertTrue(counts.containsKey("App Drawer"))
    assertTrue(counts.containsKey("Folders"))
    assertTrue(counts.containsKey("App Library"))
    assertTrue(counts.containsKey("Control Center & Joy Connect"))
    assertTrue(counts.containsKey("Dynamic Island"))
    assertTrue(counts.containsKey("J.A.R.V.I.S. AI") || counts.containsKey("Folax AI"))
    assertTrue(counts.containsKey("Dynamic Bubble & Island Activities"))
    assertTrue(counts.containsKey("Widgets & Context Menus"))
    assertTrue(counts.containsKey("Settings & Personalization"))
  }
}
