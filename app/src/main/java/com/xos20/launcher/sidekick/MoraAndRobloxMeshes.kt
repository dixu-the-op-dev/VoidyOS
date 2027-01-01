package com.xos20.launcher.sidekick

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class MoraSkin(val id: String, val label: String) {
    CLASSIC_PINK("classic_pink", "Classic Pink"),
    SILVER_WUTHERING("silver_wuthering", "Silver-Pink");

    companion object {
        fun fromId(raw: String?): MoraSkin =
            entries.firstOrNull { it.id == raw } ?: SILVER_WUTHERING
    }
}

/**
 * High-poly articulated bone-space 3D mesh set recreating the attached RedMagic Mora
 * T-pose character sheet (pure silver-white -> sakura-pink ombre hair cape, twin crimson
 * wing-horns, obsidian ear cuffs, white halter cyber bodysuit with larger articulated
 * spring-jiggling bust, black high-cut shorts, REDMAGIC utility belt, detached gauntlets
 * with crimson forearm fins, viewer-left sheer thigh-high stocking + red garter harness,
 * viewer-right bare leg, white cuff socks, and gunmetal-purple armored ankle boots).
 * Zero images — 100% sculpted 3D triangle meshes (every sub-mesh strictly <= 32767 verts).
 */
class MoraMeshSet(val skinVariant: MoraSkin = MoraSkin.SILVER_WUTHERING) {
    val torso: Mesh3d
    val bust: Mesh3d
    val skirt: Mesh3d
    val head: Mesh3d
    val eyesOpen: Mesh3d
    val eyelidsBlink: Mesh3d
    val mouthSmile: Mesh3d
    val mouthOpenCavity: Mesh3d
    val twinTailLeftA: Mesh3d
    val twinTailLeftB: Mesh3d
    val twinTailRightA: Mesh3d
    val twinTailRightB: Mesh3d
    val upperArmL: Mesh3d
    val forearmL: Mesh3d
    val upperArmR: Mesh3d
    val forearmR: Mesh3d
    val thighL: Mesh3d
    val calfBootL: Mesh3d
    val thighR: Mesh3d
    val calfBootR: Mesh3d

    val totalTriangles: Int

    init {
        val isSilver = skinVariant == MoraSkin.SILVER_WUTHERING
        // Exact sampled pastel anime palette from the attached T-pose reference sheet
        val skin = Col3f.hex(if (isSilver) 0xFFF5F2 else 0xFFEBE3)
        val skinWarm = Col3f.hex(if (isSilver) 0xF5DBD7 else 0xF4C4B6)
        val blush = Col3f.hex(0xFFB4BE)
        val hairLight = Col3f.hex(if (isSilver) 0xF8F9FD else 0xFFD9CF)
        val hairMain = Col3f.hex(if (isSilver) 0xE7EAF4 else 0xFFA2A0)
        val hairMidPink = Col3f.hex(if (isSilver) 0xFCCBD7 else 0xF38B96)
        val hairDeep = Col3f.hex(if (isSilver) 0xF9A6BA else 0xEC707C)
        val hairDark = Col3f.hex(if (isSilver) 0xE8829F else 0xC44460)
        val highlightStreak = Col3f.hex(if (isSilver) 0xFF9EB5 else 0xFFE5DC)
        val white = Col3f.hex(0xFCFDFF)
        val offWhite = Col3f.hex(0xE9ECF5)
        val silver = Col3f.hex(0xC2CAD8)
        val gunmetal = Col3f.hex(0x524A5F)
        val gunmetalDark = Col3f.hex(0x363042)
        val cyberDark = Col3f.hex(0x23242D)
        val cyberDeep = Col3f.hex(0x16171F)
        val stockingDark = Col3f.hex(0x5A4B4E)     // sheer smoky charcoal-plum front sheen
        val stockingMid = Col3f.hex(0x3B3036)
        val crimson = Col3f.hex(0xD92332)          // crisp crimson fabric/armor red (no neon blowout!)
        val crimsonBright = Col3f.hex(0xF53B48)
        val hornTip = Col3f.hex(0xFF8C9A)
        val irisTop = Col3f.hex(if (isSilver) 0x6B0F26 else 0x660F2E)
        val irisMid = Col3f.hex(if (isSilver) 0xEE2B47 else 0xFF2D5D)
        val irisBot = Col3f.hex(if (isSilver) 0xFFC2CC else 0xFFAE82)

        // 1) Sculpted high-poly slender anime torso (bare collarbone, white asymmetric halter bodysuit,
        //    exposed midriff, slanted REDMAGIC utility belt, high-cut glossy black shorts & hanging white ribbon)
        torso = MeshBuilder().apply {
            addLathe(
                center = Vec3f(0f, 0f, 0f),
                profile = listOf(
                    Tuple4(0.578f, 0.050f, 0.048f, skinWarm),    // upper slender neck
                    Tuple4(0.530f, 0.054f, 0.051f, skin),        // neck mid
                    Tuple4(0.495f, 0.068f, 0.060f, skin),        // neck base
                    Tuple4(0.470f, 0.128f, 0.082f, skin),        // bare graceful collarbone
                    Tuple4(0.436f, 0.162f, 0.092f, skin),        // upper chest skin
                    Tuple4(0.398f, 0.162f, 0.098f, white),       // white halter neckline
                    Tuple4(0.350f, 0.154f, 0.106f, white),       // upper bodice core
                    Tuple4(0.285f, 0.126f, 0.092f, white),       // slim ribcage
                    Tuple4(0.228f, 0.110f, 0.084f, white),       // bodice bottom edge
                    Tuple4(0.188f, 0.108f, 0.082f, skin),        // bare slender waist
                    Tuple4(0.120f, 0.124f, 0.090f, skin),        // bare midriff hips
                    Tuple4(0.062f, 0.156f, 0.110f, cyberDark),   // high-cut black tech shorts top
                    Tuple4(0.002f, 0.172f, 0.122f, cyberDark),   // contoured hips
                    Tuple4(-0.056f, 0.168f, 0.118f, cyberDeep)   // shorts base
                ),
                mat = Mat3d.CLOTH,
                segs = 40
            )
            // Delicate collarbone shoulders + halter straps + flat-hugging crisp crimson vertical stripes
            for (s in listOf(-1f, 1f)) {
                addEllipsoid(Vec3f(s * 0.146f, 0.444f, -0.002f), 0.052f, 0.033f, 0.058f, skin, skinWarm, Mat3d.SKIN, 16, 20)
                // Clean black halter shoulder straps rising up to neck collar
                addTaperedTube(
                    points = listOf(
                        Vec3f(s * 0.044f, 0.514f, 0.048f),
                        Vec3f(s * 0.098f, 0.462f, 0.078f),
                        Vec3f(s * 0.130f, 0.398f, 0.094f)
                    ),
                    radii = listOf(0.014f, 0.014f, 0.012f),
                    colors = listOf(white, white, offWhite),
                    mat = Mat3d.CLOTH,
                    segs = 10,
                    aspectZ = 0.38f
                )
                // Thin dark upper neck-to-shoulder harness strap framing the bare chest triangle
                addTaperedTube(
                    points = listOf(
                        Vec3f(s * 0.120f, 0.446f, 0.080f),
                        Vec3f(s * 0.056f, 0.418f, 0.116f),
                        Vec3f(0f, 0.396f, 0.122f)
                    ),
                    radii = listOf(0.0085f, 0.008f, 0.0075f),
                    colors = listOf(cyberDark, cyberDeep, cyberDark),
                    mat = Mat3d.GLOSSY,
                    segs = 8,
                    aspectZ = 0.38f
                )
                // Crisp vertical crimson fabric stripes running cleanly down both sides of the white bodice
                addTaperedTube(
                    points = listOf(
                        Vec3f(s * 0.098f, 0.304f, 0.100f),
                        Vec3f(s * 0.091f, 0.228f, 0.092f),
                        Vec3f(s * 0.084f, 0.156f, 0.085f)
                    ),
                    radii = listOf(0.010f, 0.0095f, 0.008f),
                    colors = listOf(crimsonBright, crimson, crimson),
                    mat = Mat3d.GLOSSY,
                    segs = 10,
                    aspectZ = 0.30f
                )
                // Sleek dark metallic hip utility pods flanking the belt
                addRoundedBox(Vec3f(s * 0.180f, 0.032f, 0.010f), 0.028f, 0.068f, 0.044f, gunmetal, cyberDeep, Mat3d.GLOSSY, 0.32f, 10, 14)
                addEllipsoid(Vec3f(s * 0.200f, 0.038f, 0.018f), 0.009f, 0.022f, 0.016f, crimsonBright, crimson, Mat3d.GLOSSY, 8, 10)
            }
            // Signature asymmetric pointed white bodice flap draping cleanly onto viewer-right hip (+X)
            addTaperedTube(
                points = listOf(
                    Vec3f(0.042f, 0.236f, 0.088f),
                    Vec3f(0.078f, 0.148f, 0.098f),
                    Vec3f(0.114f, 0.072f, 0.104f),
                    Vec3f(0.106f, 0.014f, 0.096f)
                ),
                radii = listOf(0.064f, 0.056f, 0.040f, 0.007f),
                colors = listOf(white, white, offWhite, silver),
                mat = Mat3d.CLOTH,
                segs = 12,
                aspectZ = 0.26f
            )
            // White high collar V-frame + black cyber choker band + ruby diamond throat jewel
            addRingTorus(Vec3f(0f, 0.526f, 0f), 0.060f, 0.011f, cyberDeep, Mat3d.GLOSSY, axis = 1, majorSegs = 28)
            addEllipsoid(Vec3f(0f, 0.526f, 0.066f), 0.016f, 0.024f, 0.012f, hornTip, crimsonBright, Mat3d.EMISSIVE, 12, 14)
            // Diagonal thin black strap across bare viewer-left (-X) waist dipping into belt
            addTaperedTube(
                points = listOf(
                    Vec3f(-0.128f, 0.132f, 0.072f),
                    Vec3f(-0.074f, 0.086f, 0.108f),
                    Vec3f(-0.016f, 0.054f, 0.118f)
                ),
                radii = listOf(0.007f, 0.0075f, 0.007f),
                colors = listOf(cyberDeep, cyberDark, cyberDeep),
                mat = Mat3d.GLOSSY,
                segs = 8,
                aspectZ = 0.36f
            )
            // Slanted REDMAGIC utility belt (silver-gray outer band + dark center plate + subtle trim)
            addRingTorus(Vec3f(0f, 0.060f, 0f), 0.158f, 0.018f, cyberDeep, Mat3d.GLOSSY, axis = 1, majorSegs = 36)
            addRoundedBox(Vec3f(0f, 0.060f, 0.118f), 0.084f, 0.022f, 0.015f, silver, gunmetalDark, Mat3d.GLOSSY, 0.28f, 8, 12)
            addRoundedBox(Vec3f(0f, 0.060f, 0.124f), 0.066f, 0.014f, 0.010f, cyberDeep, cyberDark, Mat3d.GLOSSY, 0.25f, 6, 8)
            // Viewer-LEFT (-X): Vertical crimson red thigh-garter strap dropping straight from the belt!
            addTaperedTube(
                points = listOf(
                    Vec3f(-0.138f, 0.064f, 0.078f),
                    Vec3f(-0.132f, -0.020f, 0.086f),
                    Vec3f(-0.124f, -0.090f, 0.084f)
                ),
                radii = listOf(0.013f, 0.012f, 0.011f),
                colors = listOf(crimsonBright, crimson, crimson),
                mat = Mat3d.GLOSSY,
                segs = 10,
                aspectZ = 0.34f
            )
            // Small silver belt buckle clasp on garter strap
            addRoundedBox(Vec3f(-0.133f, -0.016f, 0.090f), 0.016f, 0.012f, 0.008f, silver, offWhite, Mat3d.GLOSSY, 0.3f, 6, 8)
            // Viewer-RIGHT (+X): Signature hanging crisp white REDMAGIC tech ribbon with red buckle & tiny dark bars!
            addTaperedTube(
                points = listOf(
                    Vec3f(0.172f, 0.048f, 0.052f),
                    Vec3f(0.194f, -0.088f, 0.058f),
                    Vec3f(0.214f, -0.258f, 0.050f),
                    Vec3f(0.228f, -0.372f, 0.044f)
                ),
                radii = listOf(0.024f, 0.030f, 0.032f, 0.026f),
                colors = listOf(crimson, white, white, offWhite),
                mat = Mat3d.CLOTH,
                segs = 10,
                aspectZ = 0.18f
            )
            // Crimson clasp and dark stripe markings on the hanging white tech ribbon
            addEllipsoid(Vec3f(0.184f, -0.008f, 0.064f), 0.016f, 0.022f, 0.012f, crimsonBright, crimson, Mat3d.GLOSSY, 8, 10)
            addRoundedBox(Vec3f(0.218f, -0.285f, 0.056f), 0.022f, 0.007f, 0.006f, crimson, crimsonBright, Mat3d.GLOSSY, 0.2f, 4, 6)
            addRoundedBox(Vec3f(0.221f, -0.305f, 0.054f), 0.024f, 0.009f, 0.006f, cyberDark, cyberDeep, Mat3d.GLOSSY, 0.2f, 4, 6)
            // Subtle back spine cyber accent (visible on 360° spin!)
            addTaperedTube(
                points = listOf(Vec3f(0f, 0.455f, -0.094f), Vec3f(0f, 0.32f, -0.112f), Vec3f(0f, 0.14f, -0.090f)),
                radii = listOf(0.016f, 0.012f, 0.008f),
                colors = listOf(crimsonBright, crimson, crimson),
                mat = Mat3d.GLOSSY,
                segs = 8,
                aspectZ = 0.34f
            )
        }.build()

        // 1b) Dedicated articulated high-poly fuller bust mesh (parented to bustMat spring-damper bone!)
        //     Clad cleanly in the exact white & black RedMagic halter bodysuit with crisp glossy red trim.
        bust = MeshBuilder().apply {
            for (s in listOf(-1f, 1f)) {
                // Full, smooth high-poly rounded anime bust volume (clean ivory-skin upper cleavage)
                addEllipsoid(
                    center = Vec3f(s * 0.072f, 0.352f, 0.114f),
                    rx = 0.095f,
                    ry = 0.093f,
                    rz = 0.104f,
                    colTop = if (isSilver) skin else white,
                    colBottom = white,
                    mat = Mat3d.SKIN,
                    latSegs = 26,
                    lonSegs = 32
                )
                // Sculpted crisp white halter cup panel hugging the lower/outer hemisphere cleanly
                addEllipsoid(
                    center = Vec3f(s * 0.076f, 0.338f, 0.123f),
                    rx = 0.093f,
                    ry = 0.083f,
                    rz = 0.099f,
                    colTop = white,
                    colBottom = offWhite,
                    mat = Mat3d.CLOTH,
                    latSegs = 22,
                    lonSegs = 28
                )
                // Crisp black V-trim halter neckline hugging cleanly across upper curve
                addTaperedTube(
                    points = listOf(
                        Vec3f(s * 0.140f, 0.396f, 0.092f),
                        Vec3f(s * 0.082f, 0.390f, 0.180f),
                        Vec3f(0f, 0.362f, 0.166f)
                    ),
                    radii = listOf(0.010f, 0.010f, 0.009f),
                    colors = listOf(cyberDark, cyberDeep, cyberDark),
                    mat = Mat3d.GLOSSY,
                    segs = 10,
                    aspectZ = 0.36f
                )
                // Crisp crimson red side accent stripe hugging cleanly along outer bust curve
                addTaperedTube(
                    points = listOf(
                        Vec3f(s * 0.132f, 0.400f, 0.112f),
                        Vec3f(s * 0.126f, 0.346f, 0.182f),
                        Vec3f(s * 0.102f, 0.282f, 0.144f)
                    ),
                    radii = listOf(0.010f, 0.011f, 0.009f),
                    colors = listOf(crimsonBright, crimson, crimson),
                    mat = Mat3d.GLOSSY,
                    segs = 10,
                    aspectZ = 0.32f
                )
            }
            // Tiny dark sculpted cleavage V-shadow diamond badge centered cleanly in the black neckline
            addEllipsoid(Vec3f(0f, 0.362f, 0.171f), 0.012f, 0.018f, 0.009f, cyberDeep, crimson, Mat3d.GLOSSY, 10, 12)
        }.build()

        // 2) Flowing Waist Accent:
        //    - SILVER_WUTHERING: NO bulky pleated skirt! Just the delicate thin blush-pink rear waist drape
        //      peeking behind her viewer-left (-X) hip exactly like the T-pose reference sheet!
        //    - CLASSIC_PINK: classic short cyber pleated skirt.
        skirt = MeshBuilder().apply {
            if (isSilver) {
                addTaperedTube(
                    points = listOf(
                        Vec3f(-0.142f, 0.048f, -0.056f),
                        Vec3f(-0.178f, -0.055f, -0.072f),
                        Vec3f(-0.194f, -0.172f, -0.080f),
                        Vec3f(-0.168f, -0.258f, -0.076f)
                    ),
                    radii = listOf(0.044f, 0.054f, 0.046f, 0.008f),
                    colors = listOf(hairMidPink, Col3f.hex(0xF8B8C6), hairDeep, hairLight),
                    mat = Mat3d.CLOTH,
                    segs = 14,
                    aspectZ = 0.18f
                )
                // Tiny delicate trailing veil ribbon on inner-left rear
                addTaperedTube(
                    points = listOf(
                        Vec3f(-0.118f, 0.032f, -0.068f),
                        Vec3f(-0.132f, -0.095f, -0.082f),
                        Vec3f(-0.112f, -0.205f, -0.078f)
                    ),
                    radii = listOf(0.024f, 0.028f, 0.006f),
                    colors = listOf(hairLight, hairMidPink, hairDeep),
                    mat = Mat3d.CLOTH,
                    segs = 10,
                    aspectZ = 0.18f
                )
            } else {
                addPleatedSkirt(
                    centerY = 0.02f,
                    topRx = 0.158f,
                    topRz = 0.120f,
                    botRx = 0.258f,
                    botRz = 0.215f,
                    height = 0.245f,
                    bodyCol = cyberDark,
                    trimCol = crimsonBright,
                    pleatCount = 14,
                    pleatAmp = 0.024f,
                    segs = 44,
                    mat = Mat3d.CLOTH
                )
            }
        }.build()

        // 3) Ultra-high-poly sculpted anime head (36x48 smooth face, parted silver-white bangs,
        //    signature vertical sakura-pink highlight streak, sharp crimson wing-horns, obsidian ear cuffs)
        head = MeshBuilder().apply {
            addEllipsoid(
                center = Vec3f(0f, 0.186f, 0.008f),
                rx = 0.192f, ry = 0.206f, rz = 0.180f,
                colTop = skin, colBottom = skinWarm,
                mat = Mat3d.SKIN,
                latSegs = 36, lonSegs = 48,
                chinTaper = 0.44f,
                cheekFullness = 0.16f,
                flattenBack = 0.08f
            )
            // Delicate tiny anime nose dot & subtle soft rose cheek blush
            addEllipsoid(Vec3f(0f, 0.124f, 0.176f), 0.0065f, 0.010f, 0.009f, skin, skinWarm, Mat3d.SKIN, 10, 12)
            for (s in listOf(-1f, 1f)) {
                addEllipsoid(Vec3f(s * 0.182f, 0.162f, -0.01f), 0.020f, 0.036f, 0.018f, skin, skinWarm, Mat3d.SKIN, 10, 12)
                addEllipsoid(Vec3f(s * 0.098f, 0.114f, 0.150f), 0.036f, 0.015f, 0.008f, blush, skin, Mat3d.SKIN, 12, 14)
            }

            // Lush rounded pure silver-white crown dome with subtle part
            addEllipsoid(
                center = Vec3f(0f, 0.236f, -0.016f),
                rx = 0.222f, ry = 0.224f, rz = 0.214f,
                colTop = hairLight, colBottom = hairMain,
                mat = Mat3d.HAIR,
                latSegs = 30, lonSegs = 40
            )
            // Crisp wispy anime bangs matching the exact parted silver silhouette + pink highlight lock on viewer-right!
            val bangConfigs = listOf(
                listOf(-0.174f, -0.200f, 0.156f, 0.102f, 0.044f, 0f),
                listOf(-0.138f, -0.158f, 0.178f, 0.146f, 0.042f, 0f),
                listOf(-0.098f, -0.110f, 0.191f, 0.170f, 0.038f, 0f),
                listOf(-0.060f, -0.066f, 0.198f, 0.178f, 0.035f, 0f),
                listOf(-0.022f, -0.016f, 0.203f, 0.158f, 0.030f, 0f),
                listOf(0.008f, 0.014f, 0.205f, 0.154f, 0.026f, 0f),
                listOf(0.042f, 0.056f, 0.204f, 0.156f, 0.030f, 1f), // Signature sakura-pink vertical highlight lock!
                listOf(0.076f, 0.088f, 0.196f, 0.176f, 0.036f, 0f),
                listOf(0.112f, 0.126f, 0.186f, 0.166f, 0.038f, 0f),
                listOf(0.146f, 0.166f, 0.174f, 0.142f, 0.042f, 0f),
                listOf(0.176f, 0.202f, 0.154f, 0.100f, 0.044f, 0f)
            )
            bangConfigs.forEach { cfg ->
                val xs = cfg[0]; val xt = cfg[1]; val zo = cfg[2]; val yt = cfg[3]; val wd = cfg[4]; val isStreak = cfg[5] > 0.5f
                addTaperedTube(
                    points = listOf(
                        Vec3f(xs * 0.62f, 0.418f, zo * 0.40f),
                        Vec3f(xs, 0.314f, zo * 0.96f),
                        Vec3f((xs + xt) * 0.5f, 0.242f, zo + 0.014f),
                        Vec3f(xt, yt, zo - 0.016f)
                    ),
                    radii = listOf(wd * 0.95f, wd, wd * 0.72f, 0.005f),
                    colors = if (isStreak) listOf(hairLight, highlightStreak, highlightStreak, hairDeep)
                    else listOf(hairLight, hairLight, hairMain, hairMidPink),
                    mat = Mat3d.HAIR,
                    segs = 14,
                    aspectZ = 0.38f
                )
            }
            // Cheek-framing curved puffy side locks sweeping neatly past jawline and tapering into pink tips!
            for (s in listOf(-1f, 1f)) {
                addTaperedTube(
                    points = listOf(
                        Vec3f(s * 0.176f, 0.34f, 0.072f),
                        Vec3f(s * 0.214f, 0.20f, 0.106f),
                        Vec3f(s * 0.192f, 0.02f, 0.118f),
                        Vec3f(s * 0.158f, -0.15f, 0.108f),
                        Vec3f(s * 0.136f, -0.26f, 0.092f)
                    ),
                    radii = listOf(0.058f, 0.054f, 0.038f, 0.022f, 0.005f),
                    colors = listOf(hairLight, hairLight, hairMain, hairDeep, hairDark),
                    mat = Mat3d.HAIR,
                    segs = 14,
                    aspectZ = 0.40f
                )
                // Signature inward-curved delicate wispy cheek puff lock
                addTaperedTube(
                    points = listOf(
                        Vec3f(s * 0.168f, 0.28f, 0.098f),
                        Vec3f(s * 0.184f, 0.15f, 0.136f),
                        Vec3f(s * 0.132f, 0.05f, 0.134f)
                    ),
                    radii = listOf(0.030f, 0.024f, 0.005f),
                    colors = listOf(hairLight, hairLight, hairMain),
                    mat = Mat3d.HAIR,
                    segs = 10,
                    aspectZ = 0.38f
                )
            }
            // Layered silver-white back crown fan (blends seamlessly into the wide feathered hair cape!)
            for (i in -4..4) {
                val fx = i * 0.050f
                val curveZ = -0.174f - (1f - kotlin.math.abs(i) / 5f) * 0.046f
                addTaperedTube(
                    points = listOf(
                        Vec3f(fx * 0.65f, 0.39f, curveZ * 0.45f),
                        Vec3f(fx, 0.22f, curveZ),
                        Vec3f(fx * 1.20f, 0.03f, curveZ - 0.030f),
                        Vec3f(fx * 1.28f, -0.14f, curveZ - 0.024f)
                    ),
                    radii = listOf(0.064f, 0.062f, 0.046f, 0.016f),
                    colors = listOf(hairLight, hairLight, hairMain, hairMidPink),
                    mat = Mat3d.HAIR,
                    segs = 12,
                    aspectZ = 0.44f
                )
            }
            // Delicate flat-arched anime eyebrows
            for (s in listOf(-1f, 1f)) {
                addTaperedTube(
                    points = listOf(
                        Vec3f(s * 0.044f, 0.226f, 0.172f),
                        Vec3f(s * 0.088f, 0.236f, 0.160f),
                        Vec3f(s * 0.128f, 0.220f, 0.136f)
                    ),
                    radii = listOf(0.006f, 0.0075f, 0.0045f),
                    colors = listOf(Col3f.hex(0x9EA2B3), Col3f.hex(0x9EA2B3), Col3f.hex(0xB4B8C9)),
                    mat = Mat3d.CLOTH,
                    segs = 8,
                    aspectZ = 0.40f
                )
            }

            // Sharp Translucent Crimson Wing-Horns + Angled Obsidian Cyber Ear Cuffs (1:1 to attached sheet!)
            for (s in listOf(-1f, 1f)) {
                // Tall swept upright crimson horn blade
                addTaperedTube(
                    points = listOf(
                        Vec3f(s * 0.162f, 0.318f, 0.018f),
                        Vec3f(s * 0.232f, 0.425f, 0.002f),
                        Vec3f(s * 0.266f, 0.542f, -0.024f),
                        Vec3f(s * 0.246f, 0.665f, -0.044f)
                    ),
                    radii = listOf(0.056f, 0.050f, 0.028f, 0.004f),
                    colors = listOf(crimson, crimsonBright, hornTip, crimsonBright),
                    mat = Mat3d.GLOSSY,
                    segs = 14,
                    aspectZ = 0.24f
                )
                // Secondary flared outer crimson wing spike
                addTaperedTube(
                    points = listOf(
                        Vec3f(s * 0.194f, 0.308f, 0.002f),
                        Vec3f(s * 0.296f, 0.362f, -0.018f),
                        Vec3f(s * 0.354f, 0.412f, -0.036f)
                    ),
                    radii = listOf(0.038f, 0.028f, 0.004f),
                    colors = listOf(crimson, crimsonBright, hornTip),
                    mat = Mat3d.GLOSSY,
                    segs = 12,
                    aspectZ = 0.22f
                )
                // Angled matte obsidian cyber wing ear cuffs tucked neatly under ears
                addTaperedTube(
                    points = listOf(
                        Vec3f(s * 0.196f, 0.246f, -0.010f),
                        Vec3f(s * 0.264f, 0.194f, -0.028f),
                        Vec3f(s * 0.316f, 0.128f, -0.050f)
                    ),
                    radii = listOf(0.038f, 0.032f, 0.008f),
                    colors = listOf(gunmetal, cyberDeep, silver),
                    mat = Mat3d.GLOSSY,
                    segs = 10,
                    aspectZ = 0.36f
                )
            }
        }.build()

        // 4) Crisp almond-shaped ruby-crimson anime eyes (matching serene cool expression in sheet!)
        eyesOpen = MeshBuilder().apply {
            val whiteCol = Col3f.hex(0xFFFFFF)
            val lashCol = Col3f.hex(0x2E1A22)
            val pupilCol = Col3f.hex(0x450A1B)
            for (s in listOf(-1f, 1f)) {
                val ex = s * 0.086f
                val ey = 0.160f
                val ez = 0.150f
                // Soft almond sclera
                addEllipsoid(Vec3f(ex, ey, ez), 0.048f, 0.044f, 0.020f, whiteCol, Col3f.hex(0xF0F1F6), Mat3d.EYE_IRIS, 14, 18)
                // Rich ruby upper iris fading down into luminous sakura-pink lower crescent
                addEllipsoid(Vec3f(ex - s * 0.002f, ey - 0.002f, ez + 0.011f), 0.035f, 0.039f, 0.016f, irisTop, irisBot, Mat3d.EYE_IRIS, 14, 18)
                addEllipsoid(Vec3f(ex - s * 0.002f, ey - 0.005f, ez + 0.015f), 0.027f, 0.029f, 0.012f, irisMid, irisBot, Mat3d.EYE_IRIS, 12, 16)
                // Crisp dark ruby pupil
                addEllipsoid(Vec3f(ex - s * 0.002f, ey - 0.002f, ez + 0.020f), 0.014f, 0.018f, 0.007f, pupilCol, pupilCol, Mat3d.EYE_IRIS, 10, 12)
                // Twin razor-crisp white specular catchlights
                addEllipsoid(Vec3f(ex - 0.013f, ey + 0.014f, ez + 0.024f), 0.010f, 0.010f, 0.004f, whiteCol, whiteCol, Mat3d.EMISSIVE, 8, 10)
                addEllipsoid(Vec3f(ex + 0.012f, ey - 0.013f, ez + 0.023f), 0.006f, 0.005f, 0.003f, whiteCol, whiteCol, Mat3d.EMISSIVE, 6, 8)
                // Crisp flat-arched dark upper lash line with subtle wing
                addTaperedTube(
                    points = listOf(
                        Vec3f(ex - s * 0.044f, ey + 0.022f, ez + 0.016f),
                        Vec3f(ex, ey + 0.038f, ez + 0.021f),
                        Vec3f(ex + s * 0.054f, ey + 0.022f, ez + 0.004f)
                    ),
                    radii = listOf(0.008f, 0.011f, 0.0075f),
                    colors = listOf(lashCol, lashCol, lashCol),
                    mat = Mat3d.CLOTH,
                    segs = 10,
                    aspectZ = 0.42f
                )
            }
        }.build()

        // 5) Blinking / Happy curved anime eyelids
        eyelidsBlink = MeshBuilder().apply {
            val lashCol = Col3f.hex(0x2E1A22)
            for (s in listOf(-1f, 1f)) {
                val ex = s * 0.086f
                val ey = 0.160f
                val ez = 0.166f
                addTaperedTube(
                    points = listOf(
                        Vec3f(ex - s * 0.046f, ey - 0.003f, ez),
                        Vec3f(ex, ey + 0.020f, ez + 0.010f),
                        Vec3f(ex + s * 0.046f, ey - 0.003f, ez - 0.006f)
                    ),
                    radii = listOf(0.008f, 0.011f, 0.007f),
                    colors = listOf(lashCol, lashCol, lashCol),
                    mat = Mat3d.CLOTH,
                    segs = 10
                )
            }
        }.build()

        // 6) Tiny serene anime mouth matching the exact delicate neutral/cool expression in the image!
        mouthSmile = MeshBuilder().apply {
            val lip = Col3f.hex(0xC96C7E)
            addTaperedTube(
                points = listOf(
                    Vec3f(-0.018f, 0.068f, 0.165f),
                    Vec3f(0f, 0.066f, 0.171f),
                    Vec3f(0.018f, 0.068f, 0.165f)
                ),
                radii = listOf(0.0035f, 0.0046f, 0.0035f),
                colors = listOf(lip, lip, lip),
                mat = Mat3d.CLOTH,
                segs = 8
            )
        }.build()

        // 7) Sculpted talking open-mouth cavity
        mouthOpenCavity = MeshBuilder().apply {
            val inside = Col3f.hex(0x6E1B33)
            val tongue = Col3f.hex(0xFF8AA4)
            val teeth = Col3f.hex(0xFFF9FB)
            addEllipsoid(Vec3f(0f, 0f, 0f), 0.026f, 0.022f, 0.012f, inside, inside, Mat3d.CLOTH, 12, 16)
            addEllipsoid(Vec3f(0f, 0.010f, 0.005f), 0.019f, 0.007f, 0.008f, teeth, teeth, Mat3d.GLOSSY, 8, 12)
            addEllipsoid(Vec3f(0f, -0.010f, 0.006f), 0.015f, 0.008f, 0.009f, tongue, tongue, Mat3d.SKIN, 8, 12)
        }.build()

        // 8) WIDE Cascading Silver-White -> Sakura-Pink Feathered Hair Cape & Crescent Loops!
        //    Pure silver-white upper 2/3 fading cleanly into blush sakura-pink curled tips behind calves!
        fun buildHairCapeUpper(s: Float): Mesh3d = MeshBuilder().apply {
            val upperStrands = listOf(
                Triple(0.00f, 0.10f, 0.094f),
                Triple(0.06f, 0.22f, 0.088f),
                Triple(0.11f, 0.34f, 0.074f),
                Triple(0.15f, 0.44f, 0.056f)
            )
            upperStrands.forEach { (offX, flareX, rad) ->
                addTaperedTube(
                    points = listOf(
                        Vec3f(s * offX * 0.4f, 0.04f, -0.04f),
                        Vec3f(s * (offX + flareX * 0.45f), -0.15f, -0.11f),
                        Vec3f(s * (offX + flareX * 0.85f), -0.35f, -0.15f),
                        Vec3f(s * (offX + flareX * 1.08f), -0.52f, -0.17f)
                    ),
                    radii = listOf(rad * 0.90f, rad, rad * 0.94f, rad * 0.80f),
                    colors = listOf(hairLight, hairLight, hairLight, hairMidPink),
                    mat = Mat3d.HAIR,
                    segs = 14,
                    aspectZ = 0.36f
                )
            }
            // Sweeping outer curved sakura-pink crescent ribbon wing arcing beside her waist (exact T-pose detail!)
            addTaperedTube(
                points = listOf(
                    Vec3f(s * 0.12f, -0.08f, -0.05f),
                    Vec3f(s * 0.36f, -0.26f, -0.09f),
                    Vec3f(s * 0.50f, -0.46f, -0.10f),
                    Vec3f(s * 0.42f, -0.62f, -0.06f)
                ),
                radii = listOf(0.040f, 0.044f, 0.028f, 0.005f),
                colors = listOf(hairLight, hairMain, hairMidPink, hairDeep),
                mat = Mat3d.HAIR,
                segs = 12,
                aspectZ = 0.30f
            )
            // Second delicate inner crescent loop just below elbow!
            addTaperedTube(
                points = listOf(
                    Vec3f(s * 0.18f, -0.16f, -0.06f),
                    Vec3f(s * 0.36f, -0.34f, -0.08f),
                    Vec3f(s * 0.30f, -0.52f, -0.05f)
                ),
                radii = listOf(0.028f, 0.026f, 0.005f),
                colors = listOf(hairLight, hairMidPink, hairDeep),
                mat = Mat3d.HAIR,
                segs = 10,
                aspectZ = 0.28f
            )
        }.build()

        fun buildHairCapeLower(s: Float): Mesh3d = MeshBuilder().apply {
            // 6 graceful feathered curling pink ombre tail tips framing legs down to mid-calf!
            val fanTips = listOf(
                listOf(-0.10f, -0.03f, -0.72f, 0.058f),
                listOf(-0.02f, 0.09f, -0.84f, 0.066f),
                listOf(0.06f, 0.22f, -0.82f, 0.064f),
                listOf(0.14f, 0.35f, -0.72f, 0.054f),
                listOf(0.22f, 0.46f, -0.58f, 0.044f),
                listOf(0.28f, 0.52f, -0.44f, 0.034f)
            )
            fanTips.forEach { tip ->
                val sx = tip[0]; val ex = tip[1]; val ey = tip[2]; val wd = tip[3]
                addTaperedTube(
                    points = listOf(
                        Vec3f(s * sx, 0.02f, -0.02f),
                        Vec3f(s * (sx + (ex - sx) * 0.45f), ey * 0.42f, -0.04f),
                        Vec3f(s * (ex * 1.06f), ey * 0.78f, -0.02f),
                        Vec3f(s * (ex * 0.86f), ey, 0.04f)
                    ),
                    radii = listOf(wd, wd * 0.86f, wd * 0.52f, 0.005f),
                    colors = listOf(hairMain, hairMidPink, hairDeep, hairDark),
                    mat = Mat3d.HAIR,
                    segs = 14,
                    aspectZ = 0.30f
                )
            }
        }.build()

        twinTailLeftA = buildHairCapeUpper(-1f)
        twinTailLeftB = buildHairCapeLower(-1f)
        twinTailRightA = buildHairCapeUpper(1f)
        twinTailRightB = buildHairCapeLower(1f)

        // 9) Slender porcelain sculpted upper arms + crisp thin black bicep straps!
        fun buildUpperArm(): Mesh3d = MeshBuilder().apply {
            addLathe(
                center = Vec3f(0f, 0f, 0f),
                profile = listOf(
                    Tuple4(0.032f, 0.038f, 0.038f, skin),
                    Tuple4(-0.07f, 0.036f, 0.036f, skin),
                    Tuple4(-0.16f, 0.033f, 0.033f, skin),
                    Tuple4(-0.24f, 0.031f, 0.031f, skinWarm),
                    Tuple4(-0.26f, 0.030f, 0.030f, skinWarm)
                ),
                mat = Mat3d.SKIN,
                segs = 24
            )
            // Thin black cyber bicep band strap on upper arm
            addRingTorus(Vec3f(0f, -0.095f, 0f), 0.036f, 0.0085f, cyberDeep, Mat3d.GLOSSY, axis = 1, majorSegs = 24)
        }.build()

        // 10) Detached gunmetal-black cyber gauntlets + sharp crimson forearm fin blades + sculpted hands/fingers!
        fun buildForearm(sideSign: Float): Mesh3d = MeshBuilder().apply {
            addLathe(
                center = Vec3f(0f, 0f, 0f),
                profile = listOf(
                    Tuple4(0.015f, 0.031f, 0.031f, skin),         // bare elbow
                    Tuple4(-0.042f, 0.032f, 0.032f, skinWarm),
                    Tuple4(-0.056f, 0.040f, 0.038f, gunmetal),    // gauntlet cuff
                    Tuple4(-0.145f, 0.036f, 0.034f, cyberDark),   // sleek cyber sleeve
                    Tuple4(-0.205f, 0.031f, 0.028f, cyberDeep),   // wrist ring
                    Tuple4(-0.245f, 0.028f, 0.024f, cyberDark),   // fingerless glove back
                    Tuple4(-0.265f, 0.026f, 0.020f, skin)         // exposed palm knuckles
                ),
                mat = Mat3d.GLOSSY,
                segs = 24
            )
            // Sharp crimson red dorsal forearm blade fin
            addTaperedTube(
                points = listOf(
                    Vec3f(sideSign * 0.022f, -0.145f, -0.012f),
                    Vec3f(sideSign * 0.046f, -0.072f, -0.024f),
                    Vec3f(sideSign * 0.062f, -0.008f, -0.030f)
                ),
                radii = listOf(0.015f, 0.024f, 0.004f),
                colors = listOf(crimson, crimsonBright, hornTip),
                mat = Mat3d.GLOSSY,
                segs = 10,
                aspectZ = 0.26f
            )
            // Crisp crimson wrist accent ring
            addRingTorus(Vec3f(0f, -0.205f, 0f), 0.032f, 0.0055f, crimsonBright, Mat3d.GLOSSY, axis = 1, majorSegs = 22)
            // Sculpted delicate hand & 4 slender fingers + thumb
            addEllipsoid(Vec3f(0f, -0.278f, 0.002f), 0.028f, 0.030f, 0.015f, skin, skinWarm, Mat3d.SKIN, 10, 14)
            listOf(-0.019f, -0.006f, 0.006f, 0.019f).forEachIndexed { idx, fx ->
                val len = if (idx == 1 || idx == 2) 0.046f else 0.038f
                addTaperedTube(
                    points = listOf(Vec3f(fx, -0.296f, 0.002f), Vec3f(fx * 1.12f, -0.296f - len, 0.004f)),
                    radii = listOf(0.006f, 0.0035f),
                    colors = listOf(skin, skinWarm),
                    mat = Mat3d.SKIN,
                    segs = 6
                )
            }
            addTaperedTube(
                points = listOf(Vec3f(-sideSign * 0.024f, -0.276f, 0.010f), Vec3f(-sideSign * 0.036f, -0.308f, 0.018f)),
                radii = listOf(0.0065f, 0.0038f),
                colors = listOf(skin, skinWarm),
                mat = Mat3d.SKIN,
                segs = 6
            )
        }.build()

        upperArmL = buildUpperArm()
        forearmL = buildForearm(-1f)
        upperArmR = buildUpperArm()
        forearmR = buildForearm(1f)

        // 11) Signature Asymmetric Slender Thighs:
        //     - Viewer-LEFT (thighL at -hipX): FULL sheer smoky plum-charcoal thigh-high stocking + red garter & white buckle!
        //     - Viewer-RIGHT (thighR at +hipX): BARE pale porcelain ivory leg!
        fun buildThigh(isStockingLeg: Boolean): Mesh3d = MeshBuilder().apply {
            val midCol = if (isStockingLeg) stockingDark else skin
            val botCol = if (isStockingLeg) stockingMid else skinWarm
            addLathe(
                center = Vec3f(0f, 0f, 0f),
                profile = listOf(
                    Tuple4(0.038f, 0.086f, 0.090f, cyberDark),   // black shorts hem overlap
                    Tuple4(-0.045f, 0.086f, 0.090f, skin),       // slender upper thigh skin
                    Tuple4(-0.115f, 0.080f, 0.084f, skin),       // bare skin just above band
                    Tuple4(-0.135f, 0.078f, 0.082f, midCol),     // stocking top edge
                    Tuple4(-0.245f, 0.066f, 0.070f, midCol),     // sheer warm-charcoal mid thigh
                    Tuple4(-0.340f, 0.056f, 0.060f, botCol),     // knee taper
                    Tuple4(-0.395f, 0.052f, 0.054f, botCol)      // knee cap joint
                ),
                mat = if (isStockingLeg) Mat3d.CLOTH else Mat3d.SKIN,
                segs = 32
            )
            if (isStockingLeg) {
                // Dark top garter band + crisp crimson diagonal garter strap + white rectangular clasp buckle!
                addRingTorus(Vec3f(0f, -0.132f, 0f), 0.080f, 0.011f, gunmetalDark, Mat3d.GLOSSY, axis = 1, majorSegs = 28)
                addRingTorus(Vec3f(0f, -0.114f, 0f), 0.082f, 0.0075f, crimsonBright, Mat3d.GLOSSY, axis = 1, majorSegs = 28)
                addRoundedBox(Vec3f(0.036f, -0.114f, 0.072f), 0.022f, 0.014f, 0.009f, white, silver, Mat3d.GLOSSY, 0.30f, 6, 8)
                addEllipsoid(Vec3f(-0.020f, -0.114f, 0.082f), 0.012f, 0.014f, 0.008f, crimsonBright, crimson, Mat3d.GLOSSY, 8, 10)
            }
        }.build()

        // 12) Crisp White Flared Cuff Socks + Gunmetal-Purple Armored Ankle Boots + Crimson Side Heel Pods!
        fun buildCalfBoot(isStockingLeg: Boolean): Mesh3d = MeshBuilder().apply {
            val legCol = if (isStockingLeg) stockingDark else skin
            val legShade = if (isStockingLeg) stockingMid else skinWarm
            addLathe(
                center = Vec3f(0f, 0f, 0f),
                profile = listOf(
                    Tuple4(0.032f, 0.053f, 0.054f, legCol),      // knee joint
                    Tuple4(-0.115f, 0.052f, 0.056f, legCol),     // contoured calf muscle
                    Tuple4(-0.225f, 0.042f, 0.045f, legShade),   // lower shin
                    Tuple4(-0.285f, 0.040f, 0.042f, white),      // white cuff sock upper lip
                    Tuple4(-0.335f, 0.046f, 0.048f, offWhite),   // white sock rim
                    Tuple4(-0.355f, 0.052f, 0.056f, gunmetal),   // armored gunmetal-purple collar
                    Tuple4(-0.425f, 0.042f, 0.046f, stockingDark),// sheer smoky ankle cutout window
                    Tuple4(-0.460f, 0.044f, 0.052f, gunmetalDark)// boot foot collar
                ),
                mat = if (isStockingLeg) Mat3d.CLOTH else Mat3d.SKIN,
                segs = 28
            )
            // White flared cuff sock collar ring
            addRingTorus(Vec3f(0f, -0.295f, 0f), 0.045f, 0.011f, white, Mat3d.CLOTH, axis = 1, majorSegs = 26)
            // Sculpted gunmetal-purple shin armor plates wrapping the ankle
            addRoundedBox(Vec3f(0f, -0.358f, 0.018f), 0.056f, 0.040f, 0.054f, gunmetal, gunmetalDark, Mat3d.GLOSSY, 0.32f, 10, 14)
            addRoundedBox(Vec3f(0f, -0.332f, 0.050f), 0.022f, 0.036f, 0.016f, silver, gunmetal, Mat3d.GLOSSY, 0.28f, 8, 10)
            // Crisp crimson red outer heel pods
            for (s in listOf(-1f, 1f)) {
                addRoundedBox(Vec3f(s * 0.050f, -0.420f, -0.008f), 0.014f, 0.027f, 0.028f, crimsonBright, crimson, Mat3d.GLOSSY, 0.34f, 8, 10)
            }
            // Pointed armored gunmetal toe boot & sleek dark sole
            addRoundedBox(Vec3f(0f, -0.468f, 0.052f), 0.046f, 0.033f, 0.104f, gunmetal, gunmetalDark, Mat3d.GLOSSY, 0.42f, 12, 16)
            addRoundedBox(Vec3f(0f, -0.494f, 0.056f), 0.044f, 0.013f, 0.110f, cyberDeep, gunmetalDark, Mat3d.GLOSSY, 0.46f, 8, 12)
        }.build()

        thighL = buildThigh(true)
        calfBootL = buildCalfBoot(true)
        thighR = buildThigh(false)
        calfBootR = buildCalfBoot(false)

        totalTriangles = listOf(
            torso, bust, skirt, head, eyesOpen, eyelidsBlink, mouthSmile, mouthOpenCavity,
            twinTailLeftA, twinTailLeftB, twinTailRightA, twinTailRightB,
            upperArmL, forearmL, upperArmR, forearmR,
            thighL, calfBootL, thighR, calfBootR
        ).sumOf { it.triangleCount }
    }
}

/**
 * Articulated bone-space high-poly beveled 3D mesh set recreating the user's EXACT Roblox avatar:
 * - Dark brown layered shaggy hair
 * - Branching reindeer antlers wrapped in glowing Christmas lights!
 * - Plaid crimson & cream winter scarf with glowing pink strawberry pin
 * - Glossy white tailored blazer over dark shirt
 * - Black cargo pants & black/white sporty sneakers
 * - Back-mounted sculpted gingerbread/angelic wings & diagonal flaming katana!
 */
class RobloxMeshSet {
    val torso: Mesh3d
    val head: Mesh3d
    val eyesOpen: Mesh3d
    val eyelidsBlink: Mesh3d
    val mouthSmile: Mesh3d
    val mouthOpenCavity: Mesh3d
    val armL: Mesh3d
    val armR: Mesh3d
    val legL: Mesh3d
    val legR: Mesh3d

    val totalTriangles: Int

    init {
        val skin = Col3f.hex(0xF6D3C1)
        val skinWarm = Col3f.hex(0xE8B9A2)
        val blush = Col3f.hex(0xFF9EB0)
        val blazerWhite = Col3f.hex(0xF4F6FA)
        val blazerShade = Col3f.hex(0xD8DFEC)
        val innerDark = Col3f.hex(0x20232E)
        val cargoBlack = Col3f.hex(0x191B24)
        val cargoDeep = Col3f.hex(0x111218)
        val shoeWhite = Col3f.hex(0xF8FAFC)
        val hairBrown = Col3f.hex(0x3D281D)
        val hairDark = Col3f.hex(0x261811)
        val hairHi = Col3f.hex(0x5C3D2D)
        val antlerBrown = Col3f.hex(0x6E472D)
        val scarfRed = Col3f.hex(0xDC2626)
        val scarfCream = Col3f.hex(0xFDE68A)
        val wingGinger = Col3f.hex(0xB87333)
        val wingIcing = Col3f.hex(0xFFF5EB)
        val flameGold = Col3f.hex(0xFBBF24)
        val flameOrange = Col3f.hex(0xF97316)

        // 1) Glossy beveled R15 torso (white tailored blazer + plaid scarf + strawberry pin + gingerbread wings + flame katana!)
        torso = MeshBuilder().apply {
            addRoundedBox(Vec3f(0f, 0.24f, 0f), 0.255f, 0.285f, 0.145f, blazerWhite, blazerShade, Mat3d.GLOSSY, 0.28f, 12, 16)
            // Dark inner shirt visible inside front blazer V
            addRoundedBox(Vec3f(0f, 0.28f, 0.088f), 0.072f, 0.20f, 0.068f, innerDark, cargoDeep, Mat3d.CLOTH, 0.3f, 8, 12)
            // Blazer collar lapels + gold buttons
            for (s in listOf(-1f, 1f)) {
                addTaperedTube(
                    points = listOf(Vec3f(s * 0.09f, 0.49f, 0.132f), Vec3f(s * 0.06f, 0.31f, 0.155f), Vec3f(s * 0.04f, 0.16f, 0.152f)),
                    radii = listOf(0.028f, 0.024f, 0.016f),
                    colors = listOf(blazerWhite, blazerWhite, blazerShade),
                    mat = Mat3d.GLOSSY,
                    segs = 8,
                    aspectZ = 0.4f
                )
            }
            addEllipsoid(Vec3f(0f, 0.15f, 0.152f), 0.015f, 0.015f, 0.010f, flameGold, flameGold, Mat3d.EMISSIVE, 6, 8)
            addEllipsoid(Vec3f(0f, 0.06f, 0.152f), 0.015f, 0.015f, 0.010f, flameGold, flameGold, Mat3d.EMISSIVE, 6, 8)

            // Cozy Plaid Red & Cream Winter Scarf wrapped around neck!
            addRingTorus(Vec3f(0f, 0.515f, 0.01f), 0.165f, 0.048f, scarfRed, Mat3d.CLOTH, axis = 1, majorSegs = 22)
            addRingTorus(Vec3f(0f, 0.515f, 0.012f), 0.172f, 0.018f, scarfCream, Mat3d.CLOTH, axis = 1, majorSegs = 22)
            // Hanging scarf front tail + cute pink strawberry pin!
            addTaperedTube(
                points = listOf(Vec3f(0.11f, 0.49f, 0.145f), Vec3f(0.12f, 0.34f, 0.175f), Vec3f(0.13f, 0.17f, 0.180f)),
                radii = listOf(0.055f, 0.050f, 0.045f),
                colors = listOf(scarfRed, scarfCream, scarfRed),
                mat = Mat3d.CLOTH,
                segs = 8,
                aspectZ = 0.42f
            )
            // Pink strawberry charm pin
            addEllipsoid(Vec3f(0.11f, 0.44f, 0.195f), 0.024f, 0.028f, 0.016f, Col3f.hex(0xFF4D8D), Col3f.hex(0xFB7185), Mat3d.GLOSSY, 8, 10)
            addEllipsoid(Vec3f(0.11f, 0.466f, 0.196f), 0.020f, 0.010f, 0.010f, Col3f.hex(0x22C55E), Col3f.hex(0x16A34A), Mat3d.CLOTH, 6, 8)

            // Back-mounted sculpted Gingerbread / Angelic Wings (visible on side & 360° back spin!)
            for (s in listOf(-1f, 1f)) {
                val wingPts = listOf(
                    Vec3f(s * 0.08f, 0.34f, -0.15f),
                    Vec3f(s * 0.25f, 0.46f, -0.22f),
                    Vec3f(s * 0.44f, 0.56f, -0.26f),
                    Vec3f(s * 0.52f, 0.42f, -0.24f)
                )
                addTaperedTube(wingPts, listOf(0.06f, 0.12f, 0.10f, 0.05f), listOf(wingGinger, wingGinger, wingGinger, wingIcing), Mat3d.GLOSSY, segs = 10, aspectZ = 0.34f)
                addTaperedTube(
                    points = listOf(
                        Vec3f(s * 0.10f, 0.26f, -0.15f),
                        Vec3f(s * 0.28f, 0.30f, -0.22f),
                        Vec3f(s * 0.44f, 0.24f, -0.23f)
                    ),
                    radii = listOf(0.055f, 0.095f, 0.042f),
                    colors = listOf(wingGinger, wingGinger, wingIcing),
                    mat = Mat3d.GLOSSY,
                    segs = 8,
                    aspectZ = 0.32f
                )
                // Crisp white icing outline trims
                addTaperedTube(
                    points = wingPts.map { it + Vec3f(0f, 0.045f, -0.01f) },
                    radii = listOf(0.018f, 0.022f, 0.020f, 0.014f),
                    colors = List(4) { wingIcing },
                    mat = Mat3d.GLOSSY,
                    segs = 8
                )
            }
            // Diagonal Flaming Katana mounted across back!
            addTaperedTube(
                points = listOf(
                    Vec3f(-0.34f, 0.62f, -0.19f),
                    Vec3f(-0.18f, 0.44f, -0.20f),
                    Vec3f(0.18f, 0.04f, -0.20f),
                    Vec3f(0.38f, -0.18f, -0.18f)
                ),
                radii = listOf(0.024f, 0.022f, 0.020f, 0.008f),
                colors = listOf(cargoDeep, flameGold, flameOrange, Col3f.hex(0xFFFBEB)),
                mat = Mat3d.EMISSIVE,
                segs = 8,
                aspectZ = 0.55f
            )
            // Katana gold tsuba guard
            addRingTorus(Vec3f(-0.20f, 0.46f, -0.20f), 0.046f, 0.012f, flameGold, Mat3d.GLOSSY, axis = 1)
        }.build()

        // 2) Beveled Glossy R15 Head + Layered Shaggy Dark Brown Hair + Branching Christmas Antlers!
        head = MeshBuilder().apply {
            addRoundedBox(Vec3f(0f, 0.21f, 0f), 0.205f, 0.205f, 0.198f, skin, skinWarm, Mat3d.GLOSSY, 0.42f, 16, 22)
            // Cute warm cheek blush
            for (s in listOf(-1f, 1f)) {
                addEllipsoid(Vec3f(s * 0.105f, 0.16f, 0.182f), 0.036f, 0.018f, 0.010f, blush, skin, Mat3d.SKIN, 8, 10)
            }
            // Hair crown dome
            addEllipsoid(Vec3f(0f, 0.285f, -0.018f), 0.232f, 0.205f, 0.228f, hairHi, hairDark, Mat3d.HAIR, 16, 22)
            // Layered shaggy front hair bangs & fluffy side locks
            val locks = listOf(
                listOf(-0.19f, -0.22f, 0.16f, 0.16f, 0.055f),
                listOf(-0.12f, -0.14f, 0.205f, 0.21f, 0.058f),
                listOf(-0.04f, -0.06f, 0.215f, 0.225f, 0.054f),
                listOf(0.03f, 0.02f, 0.218f, 0.205f, 0.056f),
                listOf(0.11f, 0.14f, 0.208f, 0.22f, 0.058f),
                listOf(0.19f, 0.22f, 0.16f, 0.16f, 0.055f)
            )
            locks.forEach { cfg ->
                addTaperedTube(
                    points = listOf(
                        Vec3f(cfg[0] * 0.7f, 0.44f, 0.06f),
                        Vec3f(cfg[0], 0.34f, cfg[2]),
                        Vec3f(cfg[1], cfg[3], cfg[2] + 0.01f)
                    ),
                    radii = listOf(cfg[4] * 1.1f, cfg[4], 0.014f),
                    colors = listOf(hairHi, hairBrown, hairDark),
                    mat = Mat3d.HAIR,
                    segs = 8,
                    aspectZ = 0.55f
                )
            }
            // Fluffy back hair sweep
            for (i in -3..3) {
                val fx = i * 0.062f
                addTaperedTube(
                    points = listOf(Vec3f(fx * 0.8f, 0.41f, -0.12f), Vec3f(fx, 0.24f, -0.22f), Vec3f(fx * 1.05f, 0.11f, -0.21f)),
                    radii = listOf(0.062f, 0.056f, 0.022f),
                    colors = listOf(hairHi, hairBrown, hairDark),
                    mat = Mat3d.HAIR,
                    segs = 8,
                    aspectZ = 0.65f
                )
            }

            // Iconic Branching Reindeer Antlers + Glowing Multicolor Christmas Lights!
            val bulbColors = listOf(
                Col3f.hex(0xFF2D55), // red
                Col3f.hex(0x34C759), // green
                Col3f.hex(0xFACC15), // gold
                Col3f.hex(0x38BDF8)  // cyan
            )
            for (s in listOf(-1f, 1f)) {
                val mainPts = listOf(
                    Vec3f(s * 0.12f, 0.43f, 0.02f),
                    Vec3f(s * 0.21f, 0.54f, 0.00f),
                    Vec3f(s * 0.27f, 0.66f, -0.02f),
                    Vec3f(s * 0.30f, 0.77f, -0.01f)
                )
                addTaperedTube(mainPts, listOf(0.028f, 0.023f, 0.016f, 0.007f), List(4) { antlerBrown }, Mat3d.GLOSSY, segs = 10)
                // Inner branch tine
                addTaperedTube(
                    points = listOf(Vec3f(s * 0.21f, 0.55f, 0.0f), Vec3f(s * 0.17f, 0.65f, 0.06f)),
                    radii = listOf(0.018f, 0.006f),
                    colors = listOf(antlerBrown, antlerBrown),
                    mat = Mat3d.GLOSSY,
                    segs = 8
                )
                // Outer branch tine
                addTaperedTube(
                    points = listOf(Vec3f(s * 0.26f, 0.63f, -0.02f), Vec3f(s * 0.36f, 0.68f, -0.03f)),
                    radii = listOf(0.016f, 0.006f),
                    colors = listOf(antlerBrown, antlerBrown),
                    mat = Mat3d.GLOSSY,
                    segs = 8
                )
                // Glowing Christmas light bulbs wrapped around antlers!
                val bulbPos = listOf(
                    Vec3f(s * 0.16f, 0.49f, 0.045f),
                    Vec3f(s * 0.24f, 0.59f, 0.038f),
                    Vec3f(s * 0.34f, 0.67f, 0.012f),
                    Vec3f(s * 0.29f, 0.74f, 0.022f)
                )
                bulbPos.forEachIndexed { idx, bp ->
                    val bc = bulbColors[(idx + if (s > 0) 2 else 0) % bulbColors.size]
                    addEllipsoid(bp, 0.020f, 0.022f, 0.020f, Col3f.hex(0xFFFFFF), bc, Mat3d.EMISSIVE, 8, 10)
                }
            }
        }.build()

        // 3) Glossy 3D Expressive Roblox Eyes
        eyesOpen = MeshBuilder().apply {
            val dark = Col3f.hex(0x16161C)
            val white = Col3f.hex(0xFFFFFF)
            for (s in listOf(-1f, 1f)) {
                val ex = s * 0.075f
                addEllipsoid(Vec3f(ex, 0.21f, 0.190f), 0.030f, 0.038f, 0.016f, dark, dark, Mat3d.EYE_IRIS, 8, 12)
                addEllipsoid(Vec3f(ex - 0.010f, 0.224f, 0.204f), 0.011f, 0.012f, 0.006f, white, white, Mat3d.EMISSIVE, 6, 8)
            }
        }.build()

        eyelidsBlink = MeshBuilder().apply {
            val dark = Col3f.hex(0x1A1A22)
            for (s in listOf(-1f, 1f)) {
                val ex = s * 0.075f
                addTaperedTube(
                    points = listOf(Vec3f(ex - 0.032f, 0.206f, 0.198f), Vec3f(ex, 0.228f, 0.206f), Vec3f(ex + 0.032f, 0.206f, 0.198f)),
                    radii = listOf(0.008f, 0.010f, 0.008f),
                    colors = listOf(dark, dark, dark),
                    mat = Mat3d.CLOTH,
                    segs = 6
                )
            }
        }.build()

        mouthSmile = MeshBuilder().apply {
            val dark = Col3f.hex(0x281B22)
            addTaperedTube(
                points = listOf(Vec3f(-0.044f, 0.132f, 0.196f), Vec3f(0f, 0.116f, 0.204f), Vec3f(0.044f, 0.132f, 0.196f)),
                radii = listOf(0.006f, 0.007f, 0.006f),
                colors = listOf(dark, dark, dark),
                mat = Mat3d.CLOTH,
                segs = 6
            )
        }.build()

        mouthOpenCavity = MeshBuilder().apply {
            val inside = Col3f.hex(0x6E1B33)
            val tongue = Col3f.hex(0xFF7B9C)
            val teeth = Col3f.hex(0xFFFFFF)
            addEllipsoid(Vec3f(0f, 0f, 0f), 0.040f, 0.032f, 0.016f, inside, inside, Mat3d.CLOTH, 10, 12)
            addEllipsoid(Vec3f(0f, 0.016f, 0.008f), 0.030f, 0.009f, 0.009f, teeth, teeth, Mat3d.GLOSSY, 6, 10)
            addEllipsoid(Vec3f(0f, -0.014f, 0.008f), 0.024f, 0.012f, 0.010f, tongue, tongue, Mat3d.SKIN, 6, 10)
        }.build()

        // 4) Glossy beveled R15 Arms (white blazer sleeves + warm skin hands)
        fun buildArm(): Mesh3d = MeshBuilder().apply {
            addRoundedBox(Vec3f(0f, -0.18f, 0f), 0.115f, 0.225f, 0.118f, blazerWhite, blazerShade, Mat3d.GLOSSY, 0.30f, 10, 14)
            addRoundedBox(Vec3f(0f, -0.45f, 0f), 0.095f, 0.088f, 0.098f, skin, skinWarm, Mat3d.GLOSSY, 0.38f, 8, 12)
        }.build()
        armL = buildArm()
        armR = buildArm()

        // 5) Black cargo pants + side pocket panels + black/white sporty sneakers!
        fun buildLeg(s: Float): Mesh3d = MeshBuilder().apply {
            addRoundedBox(Vec3f(0f, -0.24f, 0f), 0.118f, 0.255f, 0.122f, cargoBlack, cargoDeep, Mat3d.GLOSSY, 0.28f, 10, 14)
            // Cargo pocket block on outer thigh
            addRoundedBox(Vec3f(s * 0.118f, -0.21f, 0f), 0.024f, 0.085f, 0.072f, innerDark, cargoDeep, Mat3d.CLOTH, 0.3f, 6, 10)
            // Sporty black/white sneaker
            addRoundedBox(Vec3f(0f, -0.50f, 0.032f), 0.120f, 0.068f, 0.148f, cargoBlack, cargoDeep, Mat3d.GLOSSY, 0.36f, 8, 12)
            addRoundedBox(Vec3f(0f, -0.556f, 0.032f), 0.124f, 0.022f, 0.152f, shoeWhite, blazerShade, Mat3d.GLOSSY, 0.38f, 6, 10)
        }.build()
        legL = buildLeg(-1f)
        legR = buildLeg(1f)

        totalTriangles = listOf(torso, head, eyesOpen, eyelidsBlink, mouthSmile, mouthOpenCavity, armL, armR, legL, legR).sumOf { it.triangleCount }
    }
}

object SidekickMeshLibrary {
    val moraClassic by lazy { MoraMeshSet(MoraSkin.CLASSIC_PINK) }
    val moraSilver by lazy { MoraMeshSet(MoraSkin.SILVER_WUTHERING) }
    val mora by lazy { moraClassic }
    val roblox by lazy { RobloxMeshSet() }

    fun moraFor(skin: MoraSkin): MoraMeshSet = when (skin) {
        MoraSkin.CLASSIC_PINK -> moraClassic
        MoraSkin.SILVER_WUTHERING -> moraSilver
    }
}
