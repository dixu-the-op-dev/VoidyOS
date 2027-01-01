package com.xos20.launcher

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.xos20.launcher.sidekick.Mesh3d
import com.xos20.launcher.sidekick.SidekickMeshLibrary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Sidekick3dStabilityTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        VoidLauncherThemeStore.resetForTest()
        context.getSharedPreferences("void_launcher_theme", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("xos_charging_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun assertMeshValid(name: String, mesh: Mesh3d) {
        assertTrue("$name vertexCount must be > 0", mesh.vertexCount > 0)
        assertTrue(
            "$name vertexCount (${mesh.vertexCount}) exceeds signed Short max 32767",
            mesh.vertexCount <= 32767
        )
        assertEquals(
            "$name vertexData length mismatch",
            mesh.vertexCount * Mesh3d.STRIDE_FLOATS,
            mesh.vertexData.size
        )
        assertTrue("$name indices must be multiple of 3", mesh.indices.size % 3 == 0)
        for (idx in mesh.indices) {
            val u = idx.toInt() and 0xFFFF
            assertTrue("$name invalid index $u >= ${mesh.vertexCount}", u in 0 until mesh.vertexCount)
        }
        for (v in mesh.vertexData) {
            assertTrue("$name contains NaN/Infinite vertex float", v.isFinite())
        }
        // Verify direct NIO buffers initialize cleanly
        assertEquals(mesh.vertexData.size, mesh.vertexBuffer.capacity())
        assertEquals(mesh.indices.size, mesh.indexBuffer.capacity())
    }

    @Test
    fun moraMeshes_haveValidVertexCountsIndicesAndFiniteFloats() {
        listOf("moraClassic" to SidekickMeshLibrary.moraClassic, "moraSilver" to SidekickMeshLibrary.moraSilver).forEach { (prefix, m) ->
            assertMeshValid("$prefix.torso", m.torso)
            assertMeshValid("$prefix.bust", m.bust)
            assertMeshValid("$prefix.skirt", m.skirt)
            assertMeshValid("$prefix.head", m.head)
            assertMeshValid("$prefix.eyesOpen", m.eyesOpen)
            assertMeshValid("$prefix.eyelidsBlink", m.eyelidsBlink)
            assertMeshValid("$prefix.mouthSmile", m.mouthSmile)
            assertMeshValid("$prefix.mouthOpenCavity", m.mouthOpenCavity)
            assertMeshValid("$prefix.twinTailLeftA", m.twinTailLeftA)
            assertMeshValid("$prefix.twinTailLeftB", m.twinTailLeftB)
            assertMeshValid("$prefix.twinTailRightA", m.twinTailRightA)
            assertMeshValid("$prefix.twinTailRightB", m.twinTailRightB)
            assertMeshValid("$prefix.upperArmL", m.upperArmL)
            assertMeshValid("$prefix.forearmL", m.forearmL)
            assertMeshValid("$prefix.upperArmR", m.upperArmR)
            assertMeshValid("$prefix.forearmR", m.forearmR)
            assertMeshValid("$prefix.thighL", m.thighL)
            assertMeshValid("$prefix.calfBootL", m.calfBootL)
            assertMeshValid("$prefix.thighR", m.thighR)
            assertMeshValid("$prefix.calfBootR", m.calfBootR)
        }
    }

    @Test
    fun robloxMeshes_haveValidVertexCountsIndicesAndFiniteFloats() {
        val r = SidekickMeshLibrary.roblox
        assertMeshValid("roblox.torso", r.torso)
        assertMeshValid("roblox.head", r.head)
        assertMeshValid("roblox.eyesOpen", r.eyesOpen)
        assertMeshValid("roblox.eyelidsBlink", r.eyelidsBlink)
        assertMeshValid("roblox.mouthSmile", r.mouthSmile)
        assertMeshValid("roblox.mouthOpenCavity", r.mouthOpenCavity)
        assertMeshValid("roblox.armL", r.armL)
        assertMeshValid("roblox.armR", r.armR)
        assertMeshValid("roblox.legL", r.legL)
        assertMeshValid("roblox.legR", r.legR)
    }

    @Test
    fun glslShaders_avoidGlslEs300OnlyMat3Constructor() {
        val candidates = listOf(
            File("src/main/java/com/xos20/launcher/sidekick/Sidekick3dRigEngine.kt"),
            File("app/src/main/java/com/xos20/launcher/sidekick/Sidekick3dRigEngine.kt")
        )
        val file = candidates.firstOrNull { it.exists() }
        assertTrue("Sidekick3dRigEngine.kt should be readable", file != null)
        val src = file!!.readText()
        assertFalse("GLSL ES 1.00 forbids mat3(uModel) constructor", src.contains("mat3(uModel)"))
        assertTrue("Expected explicit column mat3 normMat extraction", src.contains("uModel[0].xyz"))
        assertFalse("GLSL pow(1.0 - ndv) can yield NaN on mobile GPUs", src.contains("pow(1.0 - ndv"))
        assertTrue("Expected per-context VBO generation", src.contains("glGenBuffers"))
        assertTrue("Expected main-thread handler dispatch for fallback", src.contains("mainHandler.post"))
        assertTrue("Expected inverted-hull anime outline vertex shader", src.contains("OUTLINE_VERTEX_SHADER"))
        assertTrue("Expected inverted-hull anime outline fragment shader", src.contains("OUTLINE_FRAGMENT_SHADER"))
        assertTrue("Expected front-face culling for outline pass", src.contains("GLES20.GL_FRONT"))
    }

    @Test
    fun voidLauncherFirstLaunchSetup_andGuideFlowTransitionsCleanly() {
        VoidLauncherThemeStore.ensureLoaded(context)
        assertTrue("First launch should open setup overlay", VoidLauncherThemeStore.showSetupOverlay)
        assertFalse("Guide should wait until Let's Go", VoidLauncherThemeStore.showLauncherGuide)

        VoidLauncherThemeStore.completeSetupAndStartGuide(context)
        assertFalse(VoidLauncherThemeStore.showSetupOverlay)
        assertTrue(VoidLauncherThemeStore.setupCompleted)
        assertTrue(VoidLauncherThemeStore.showLauncherGuide)

        VoidLauncherThemeStore.finishLauncherGuide(context)
        assertFalse(VoidLauncherThemeStore.showLauncherGuide)
        assertTrue(VoidLauncherThemeStore.guideCompleted)
    }

    @Test
    fun chargingProfileStore_persistsAllModes() {
        assertEquals(ChargingProfileMode.SMART, ChargingProfileStore.load(context))
        ChargingProfileStore.save(context, ChargingProfileMode.HYPER)
        assertEquals(ChargingProfileMode.HYPER, ChargingProfileStore.load(context))
        ChargingProfileStore.save(context, ChargingProfileMode.LOW_TEMP)
        assertEquals(ChargingProfileMode.LOW_TEMP, ChargingProfileStore.load(context))
    }
}
