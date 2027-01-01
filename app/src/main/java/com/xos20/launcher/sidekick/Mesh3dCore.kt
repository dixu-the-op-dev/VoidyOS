package com.xos20.launcher.sidekick

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Material shader modes passed per vertex to the GLSL cel-shading PBR shader.
 */
object Mat3d {
    const val SKIN = 0f          // Soft ramped anime cel-shading with warm rose shadow tint
    const val HAIR = 1f          // Silky anisotropic angel-ring specular highlight
    const val CLOTH = 2f         // Soft matte fabric with subtle rim light
    const val GLOSSY = 3f        // Smooth Blinn-Phong plastic / armor / boots / R15 vinyl
    const val EMISSIVE = 4f      // Glowing neon core / horns / LEDs / Christmas lights / flame
    const val EYE_IRIS = 5f      // Self-lit vivid iris + sharp catchlight gloss
}

data class Vec3f(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: Vec3f) = Vec3f(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3f) = Vec3f(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3f(x * s, y * s, z * s)
    fun dot(o: Vec3f) = x * o.x + y * o.y + z * o.z
    fun cross(o: Vec3f) = Vec3f(
        y * o.z - z * o.y,
        z * o.x - x * o.z,
        x * o.y - y * o.x
    )
    fun length(): Float = sqrt(x * x + y * y + z * z)
    fun normalized(): Vec3f {
        val len = length()
        return if (len > 1e-5f) Vec3f(x / len, y / len, z / len) else Vec3f(0f, 1f, 0f)
    }
}

data class Col3f(val r: Float, val g: Float, val b: Float) {
    companion object {
        fun hex(rgb: Int): Col3f = Col3f(
            ((rgb ushr 16) and 0xFF) / 255f,
            ((rgb ushr 8) and 0xFF) / 255f,
            (rgb and 0xFF) / 255f
        )
    }
    fun lerp(o: Col3f, t: Float): Col3f {
        val k = t.coerceIn(0f, 1f)
        return Col3f(r + (o.r - r) * k, g + (o.g - g) * k, b + (o.b - b) * k)
    }
}

/**
 * Interleaved vertex layout: x, y, z, nx, ny, nz, r, g, b, matType (10 floats = 40 bytes per vertex).
 */
class Mesh3d(
    val vertexData: FloatArray,
    val indices: ShortArray,
    val vertexCount: Int,
    val triangleCount: Int
) {
    val vertexBuffer: FloatBuffer by lazy {
        ByteBuffer.allocateDirect(vertexData.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(vertexData)
                position(0)
            }
    }

    val indexBuffer: ShortBuffer by lazy {
        ByteBuffer.allocateDirect(indices.size * 2)
            .order(ByteOrder.nativeOrder())
            .asShortBuffer()
            .apply {
                put(indices)
                position(0)
            }
    }

    companion object {
        const val STRIDE_FLOATS = 10
        const val STRIDE_BYTES = STRIDE_FLOATS * 4
    }
}

/**
 * High-poly procedural mesh builder for sculpted anime & glossy R15 3D characters.
 * Guarantees outward-facing counter-clockwise winding and smooth vertex normals.
 */
class MeshBuilder {
    private val verts = ArrayList<Float>(4096)
    private val idxs = ArrayList<Short>(8192)

    private fun addVertex(p: Vec3f, n: Vec3f, c: Col3f, mat: Float): Int {
        val id = verts.size / Mesh3d.STRIDE_FLOATS
        val nn = n.normalized()
        verts.add(p.x); verts.add(p.y); verts.add(p.z)
        verts.add(nn.x); verts.add(nn.y); verts.add(nn.z)
        verts.add(c.r); verts.add(c.g); verts.add(c.b)
        verts.add(mat)
        return id
    }

    private fun addTri(a: Int, b: Int, c: Int) {
        idxs.add(a.toShort())
        idxs.add(b.toShort())
        idxs.add(c.toShort())
    }

    /**
     * Smooth sculpted ellipsoid with optional vertical color gradient & anime V-line chin taper.
     */
    fun addEllipsoid(
        center: Vec3f,
        rx: Float,
        ry: Float,
        rz: Float,
        colTop: Col3f,
        colBottom: Col3f = colTop,
        mat: Float = Mat3d.CLOTH,
        latSegs: Int = 14,
        lonSegs: Int = 18,
        chinTaper: Float = 0f,
        cheekFullness: Float = 0f,
        flattenBack: Float = 0f
    ) {
        val base = verts.size / Mesh3d.STRIDE_FLOATS
        for (i in 0..latSegs) {
            val v = i.toFloat() / latSegs
            val theta = v * PI.toFloat() // 0 = top pole, PI = bottom pole
            val sinT = sin(theta)
            val cosT = cos(theta)
            val col = colTop.lerp(colBottom, v)

            for (j in 0..lonSegs) {
                val u = j.toFloat() / lonSegs
                val phi = u * (2f * PI.toFloat())
                val sinP = sin(phi)
                val cosP = cos(phi)

                var lx = cosP * sinT * rx
                val ly = cosT * ry
                var lz = sinP * sinT * rz

                // Sculpt anime V-line jaw tapering below eye line
                if (chinTaper > 0f && cosT < 0.1f) {
                    val jaw = ((-cosT + 0.1f) / 1.1f).coerceIn(0f, 1f)
                    val frontFactor = (sinP.coerceAtLeast(0f))
                    val sx = 1f - jaw * jaw * chinTaper
                    val sz = 1f - jaw * jaw * (chinTaper * 0.65f - frontFactor * 0.18f)
                    lx *= sx
                    lz *= sz
                }
                if (cheekFullness > 0f && cosT in -0.55f..0.1f && sinP > 0f) {
                    val ch = (1f - kotlin.math.abs(cosT + 0.22f) / 0.35f).coerceIn(0f, 1f)
                    lx *= 1f + ch * cheekFullness * sinP
                    lz *= 1f + ch * cheekFullness * 0.55f * sinP
                }
                if (flattenBack > 0f && sinP < 0f) {
                    lz *= 1f - flattenBack * (-sinP)
                }

                val n = Vec3f(lx / (rx * rx + 1e-4f), ly / (ry * ry + 1e-4f), lz / (rz * rz + 1e-4f))
                addVertex(center + Vec3f(lx, ly, lz), n, col, mat)
            }
        }
        val row = lonSegs + 1
        for (i in 0 until latSegs) {
            for (j in 0 until lonSegs) {
                val a = base + i * row + j
                val b = a + 1
                val c = a + row
                val d = c + 1
                // Outward CCW winding
                addTri(a, b, d)
                addTri(a, d, c)
            }
        }
    }

    /**
     * Smooth body-of-revolution lathe mesh (ideal for sculpted torso, flared skirts, cyber boots, necks, collars).
     * Profile points are (y, rx, rz, color).
     */
    fun addLathe(
        center: Vec3f,
        profile: List<Tuple4<Float, Float, Float, Col3f>>,
        mat: Float = Mat3d.CLOTH,
        segs: Int = 20,
        capTop: Boolean = true,
        capBottom: Boolean = true
    ) {
        if (profile.size < 2) return
        val base = verts.size / Mesh3d.STRIDE_FLOATS
        val rows = profile.size
        for (r in 0 until rows) {
            val cur = profile[r]
            val prev = profile[(r - 1).coerceAtLeast(0)]
            val next = profile[(r + 1).coerceAtMost(rows - 1)]
            val dy = next.a - prev.a
            val dr = ((next.b + next.c) - (prev.b + prev.c)) * 0.5f

            for (s in 0..segs) {
                val phi = (s.toFloat() / segs) * (2f * PI.toFloat())
                val cx = cos(phi)
                val cz = sin(phi)
                val p = center + Vec3f(cx * cur.b, cur.a, cz * cur.c)
                val n = Vec3f(cx * dy, -dr, cz * dy)
                addVertex(p, if (n.length() > 1e-4f) n else Vec3f(cx, 0f, cz), cur.d, mat)
            }
        }
        val stride = segs + 1
        for (r in 0 until rows - 1) {
            for (s in 0 until segs) {
                val a = base + r * stride + s
                val b = a + 1
                val c = a + stride
                val d = c + 1
                // Profile top -> bottom (decreasing y) => CCW outward is (a, b, d), (a, d, c)
                // Profile bottom -> top (increasing y) => check sign
                if (profile.first().a >= profile.last().a) {
                    addTri(a, b, d)
                    addTri(a, d, c)
                } else {
                    addTri(a, d, b)
                    addTri(a, c, d)
                }
            }
        }
        if (capTop) {
            val top = profile.first()
            val cIdx = addVertex(center + Vec3f(0f, top.a, 0f), Vec3f(0f, if (profile.first().a >= profile.last().a) 1f else -1f, 0f), top.d, mat)
            for (s in 0 until segs) {
                val a = base + s
                val b = a + 1
                if (profile.first().a >= profile.last().a) addTri(cIdx, b, a) else addTri(cIdx, a, b)
            }
        }
        if (capBottom) {
            val bot = profile.last()
            val rowOff = base + (rows - 1) * stride
            val cIdx = addVertex(center + Vec3f(0f, bot.a, 0f), Vec3f(0f, if (profile.first().a >= profile.last().a) -1f else 1f, 0f), bot.d, mat)
            for (s in 0 until segs) {
                val a = rowOff + s
                val b = a + 1
                if (profile.first().a >= profile.last().a) addTri(cIdx, a, b) else addTri(cIdx, b, a)
            }
        }
    }

    /**
     * Smooth curved tapered tube along an arbitrary 3D spline (for flowing anime hair locks,
     * twin-tails, horns, antlers, scarf tails, arms, fingers, katana hilt!).
     * Radii can be elliptical via aspectZ.
     */
    fun addTaperedTube(
        points: List<Vec3f>,
        radii: List<Float>,
        colors: List<Col3f>,
        mat: Float = Mat3d.HAIR,
        segs: Int = 12,
        aspectZ: Float = 1.0f,
        capEnds: Boolean = true
    ) {
        if (points.size < 2) return
        val base = verts.size / Mesh3d.STRIDE_FLOATS
        var prevSide = Vec3f(1f, 0f, 0f)
        for (i in points.indices) {
            val p = points[i]
            val tangent = when (i) {
                0 -> (points[1] - points[0]).normalized()
                points.lastIndex -> (points[i] - points[i - 1]).normalized()
                else -> (points[i + 1] - points[i - 1]).normalized()
            }
            val ref = if (kotlin.math.abs(tangent.dot(prevSide)) > 0.92f) Vec3f(0f, 0f, 1f) else prevSide
            var side = tangent.cross(ref).normalized()
            if (side.length() < 1e-4f) side = Vec3f(1f, 0f, 0f)
            val up = side.cross(tangent).normalized()
            prevSide = side

            val r = radii[i].coerceAtLeast(0.002f)
            val col = colors[i]
            for (s in 0..segs) {
                val phi = (s.toFloat() / segs) * (2f * PI.toFloat())
                val cs = cos(phi)
                val sn = sin(phi)
                val offset = side * (cs * r) + up * (sn * r * aspectZ)
                val normal = side * (cs / max(0.01f, r)) + up * (sn / max(0.01f, r * aspectZ))
                addVertex(p + offset, normal, col, mat)
            }
        }
        val stride = segs + 1
        for (i in 0 until points.lastIndex) {
            for (s in 0 until segs) {
                val a = base + i * stride + s
                val b = a + 1
                val c = a + stride
                val d = c + 1
                addTri(a, d, b)
                addTri(a, c, d)
            }
        }
        if (capEnds) {
            val tStart = (points[1] - points[0]).normalized() * -1f
            val c0 = addVertex(points.first(), tStart, colors.first(), mat)
            for (s in 0 until segs) addTri(c0, base + s, base + s + 1)

            val lastRow = base + points.lastIndex * stride
            val tEnd = (points.last() - points[points.lastIndex - 1]).normalized()
            val c1 = addVertex(points.last(), tEnd, colors.last(), mat)
            for (s in 0 until segs) addTri(c1, lastRow + s + 1, lastRow + s)
        }
    }

    /**
     * Smooth beveled rounded 3D box (superellipsoid) so R15 Roblox limbs catch glossy studio highlights
     * instead of flat sharp Minecraft edges!
     */
    fun addRoundedBox(
        center: Vec3f,
        hx: Float,
        hy: Float,
        hz: Float,
        colTop: Col3f,
        colBottom: Col3f = colTop,
        mat: Float = Mat3d.GLOSSY,
        bevelPower: Float = 0.24f,
        latSegs: Int = 12,
        lonSegs: Int = 16
    ) {
        fun spow(v: Float, p: Float): Float {
            val s = if (v < 0f) -1f else 1f
            return s * Math.pow(kotlin.math.abs(v).toDouble(), p.toDouble()).toFloat()
        }
        val base = verts.size / Mesh3d.STRIDE_FLOATS
        for (i in 0..latSegs) {
            val v = i.toFloat() / latSegs
            val theta = v * PI.toFloat()
            val sinT = sin(theta)
            val cosT = cos(theta)
            val col = colTop.lerp(colBottom, v)
            for (j in 0..lonSegs) {
                val u = j.toFloat() / lonSegs
                val phi = u * (2f * PI.toFloat())
                val sinP = sin(phi)
                val cosP = cos(phi)

                val lx = hx * spow(sinT, bevelPower) * spow(cosP, bevelPower)
                val ly = hy * spow(cosT, bevelPower)
                val lz = hz * spow(sinT, bevelPower) * spow(sinP, bevelPower)

                // Analytical superellipsoid normal blended with spherical normal for creamy studio rim highlights
                val nx = spow(sinT, 2f - bevelPower) * spow(cosP, 2f - bevelPower) / max(0.01f, hx)
                val ny = spow(cosT, 2f - bevelPower) / max(0.01f, hy)
                val nz = spow(sinT, 2f - bevelPower) * spow(sinP, 2f - bevelPower) / max(0.01f, hz)
                val nSmooth = Vec3f(nx, ny, nz).normalized()
                val nSph = Vec3f(lx / max(0.01f, hx), ly / max(0.01f, hy), lz / max(0.01f, hz)).normalized()
                val finalN = (nSmooth * 0.72f + nSph * 0.28f).normalized()
                addVertex(center + Vec3f(lx, ly, lz), finalN, col, mat)
            }
        }
        val row = lonSegs + 1
        for (i in 0 until latSegs) {
            for (j in 0 until lonSegs) {
                val a = base + i * row + j
                val b = a + 1
                val c = a + row
                val d = c + 1
                addTri(a, b, d)
                addTri(a, d, c)
            }
        }
    }

    /**
     * Sculpted ruffled pleated anime mini-skirt with subtle trim stripe along bottom hem.
     */
    fun addPleatedSkirt(
        centerY: Float,
        topRx: Float,
        topRz: Float,
        botRx: Float,
        botRz: Float,
        height: Float,
        bodyCol: Col3f,
        trimCol: Col3f,
        pleatCount: Int = 14,
        pleatAmp: Float = 0.022f,
        segs: Int = 42,
        mat: Float = Mat3d.CLOTH
    ) {
        val base = verts.size / Mesh3d.STRIDE_FLOATS
        val rings = 5
        for (r in 0..rings) {
            val t = r.toFloat() / rings
            val y = centerY - t * height
            val rxBase = topRx + (botRx - topRx) * t
            val rzBase = topRz + (botRz - topRz) * t
            val col = when {
                t >= 0.80f -> trimCol
                t >= 0.72f -> bodyCol.lerp(trimCol, 0.35f)
                else -> bodyCol.lerp(Col3f(bodyCol.r * 0.75f, bodyCol.g * 0.75f, bodyCol.b * 0.82f), 1f - t)
            }
            val curMat = if (t >= 0.84f) Mat3d.EMISSIVE else mat
            for (s in 0..segs) {
                val phi = (s.toFloat() / segs) * (2f * PI.toFloat())
                val pleat = sin(phi * pleatCount) * pleatAmp * (0.25f + t * 0.75f)
                val rx = rxBase + pleat
                val rz = rzBase + pleat
                val cx = cos(phi)
                val cz = sin(phi)
                val pleatTilt = cos(phi * pleatCount) * 0.25f * (0.25f + t * 0.75f)
                val n = Vec3f(cx + (-cz) * pleatTilt, 0.32f, cz + cx * pleatTilt)
                addVertex(Vec3f(cx * rx, y, cz * rz), n, col, curMat)
            }
        }
        val stride = segs + 1
        for (r in 0 until rings) {
            for (s in 0 until segs) {
                val a = base + r * stride + s
                val b = a + 1
                val c = a + stride
                val d = c + 1
                // Both outer and inner faces for clean silhouette when dancing/spinning!
                addTri(a, b, d)
                addTri(a, d, c)
                addTri(a, d, b)
                addTri(a, c, d)
            }
        }
    }

    /**
     * Curved glowing halo/ring disc (for headset LED rings, chest reactor, boot cuffs).
     */
    fun addRingTorus(
        center: Vec3f,
        majorR: Float,
        minorR: Float,
        color: Col3f,
        mat: Float = Mat3d.EMISSIVE,
        axis: Int = 2, // 0=X, 1=Y, 2=Z
        majorSegs: Int = 18,
        minorSegs: Int = 8
    ) {
        val base = verts.size / Mesh3d.STRIDE_FLOATS
        for (i in 0..majorSegs) {
            val u = (i.toFloat() / majorSegs) * (2f * PI.toFloat())
            val cu = cos(u); val su = sin(u)
            for (j in 0..minorSegs) {
                val v = (j.toFloat() / minorSegs) * (2f * PI.toFloat())
                val cv = cos(v); val sv = sin(v)
                val r = majorR + minorR * cv
                val lx = r * cu
                val ly = r * su
                val lz = minorR * sv
                val nxl = cv * cu
                val nyl = cv * su
                val nzl = sv
                val p = when (axis) {
                    0 -> Vec3f(lz, lx, ly)
                    1 -> Vec3f(lx, lz, ly)
                    else -> Vec3f(lx, ly, lz)
                }
                val n = when (axis) {
                    0 -> Vec3f(nzl, nxl, nyl)
                    1 -> Vec3f(nxl, nzl, nyl)
                    else -> Vec3f(nxl, nyl, nzl)
                }
                addVertex(center + p, n, color, mat)
            }
        }
        val stride = minorSegs + 1
        for (i in 0 until majorSegs) {
            for (j in 0 until minorSegs) {
                val a = base + i * stride + j
                val b = a + 1
                val c = a + stride
                val d = c + 1
                addTri(a, d, b)
                addTri(a, c, d)
            }
        }
    }

    fun build(): Mesh3d {
        val vArr = verts.toFloatArray()
        val iArr = idxs.toShortArray()
        return Mesh3d(vArr, iArr, vArr.size / Mesh3d.STRIDE_FLOATS, iArr.size / 3)
    }
}

data class Tuple4<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

/**
 * Pure Kotlin 4x4 column-major matrix math helper (works on GPU GLES20 AND Robolectric JVM tests!).
 */
object Mat4 {
    fun identity(out: FloatArray = FloatArray(16)): FloatArray {
        out.fill(0f)
        out[0] = 1f; out[5] = 1f; out[10] = 1f; out[15] = 1f
        return out
    }

    fun copy(src: FloatArray, dst: FloatArray) {
        System.arraycopy(src, 0, dst, 0, 16)
    }

    fun multiply(out: FloatArray, a: FloatArray, b: FloatArray) {
        val res = FloatArray(16)
        for (col in 0..3) {
            for (row in 0..3) {
                res[col * 4 + row] =
                    a[0 * 4 + row] * b[col * 4 + 0] +
                    a[1 * 4 + row] * b[col * 4 + 1] +
                    a[2 * 4 + row] * b[col * 4 + 2] +
                    a[3 * 4 + row] * b[col * 4 + 3]
            }
        }
        System.arraycopy(res, 0, out, 0, 16)
    }

    fun translate(m: FloatArray, x: Float, y: Float, z: Float) {
        m[12] += m[0] * x + m[4] * y + m[8] * z
        m[13] += m[1] * x + m[5] * y + m[9] * z
        m[14] += m[2] * x + m[6] * y + m[10] * z
        m[15] += m[3] * x + m[7] * y + m[11] * z
    }

    fun scale(m: FloatArray, sx: Float, sy: Float, sz: Float) {
        for (i in 0..3) {
            m[i] *= sx
            m[4 + i] *= sy
            m[8 + i] *= sz
        }
    }

    fun rotateX(m: FloatArray, deg: Float) {
        if (deg == 0f) return
        val rad = deg * (PI.toFloat() / 180f)
        val c = cos(rad); val s = sin(rad)
        val r = identity()
        r[5] = c; r[6] = s
        r[9] = -s; r[10] = c
        multiply(m, m, r)
    }

    fun rotateY(m: FloatArray, deg: Float) {
        if (deg == 0f) return
        val rad = deg * (PI.toFloat() / 180f)
        val c = cos(rad); val s = sin(rad)
        val r = identity()
        r[0] = c; r[2] = -s
        r[8] = s; r[10] = c
        multiply(m, m, r)
    }

    fun rotateZ(m: FloatArray, deg: Float) {
        if (deg == 0f) return
        val rad = deg * (PI.toFloat() / 180f)
        val c = cos(rad); val s = sin(rad)
        val r = identity()
        r[0] = c; r[1] = s
        r[4] = -s; r[5] = c
        multiply(m, m, r)
    }

    fun perspective(out: FloatArray, fovyDeg: Float, aspect: Float, near: Float, far: Float) {
        val f = 1f / kotlin.math.tan(fovyDeg * (PI.toFloat() / 360f))
        out.fill(0f)
        out[0] = f / aspect
        out[5] = f
        out[10] = (far + near) / (near - far)
        out[11] = -1f
        out[14] = (2f * far * near) / (near - far)
    }

    fun lookAt(out: FloatArray, eyeX: Float, eyeY: Float, eyeZ: Float, centerX: Float, centerY: Float, centerZ: Float, upX: Float, upY: Float, upZ: Float) {
        val fx = centerX - eyeX; val fy = centerY - eyeY; val fz = centerZ - eyeZ
        val rlf = 1f / sqrt(fx * fx + fy * fy + fz * fz)
        val f0 = fx * rlf; val f1 = fy * rlf; val f2 = fz * rlf

        var sx = f1 * upZ - f2 * upY
        var sy = f2 * upX - f0 * upZ
        var sz = f0 * upY - f1 * upX
        val rls = 1f / sqrt(sx * sx + sy * sy + sz * sz)
        sx *= rls; sy *= rls; sz *= rls

        val ux = sy * f2 - sz * f1
        val uy = sz * f0 - sx * f2
        val uz = sx * f1 - sy * f0

        out[0] = sx;  out[4] = sy;  out[8]  = sz;  out[12] = 0f
        out[1] = ux;  out[5] = uy;  out[9]  = uz;  out[13] = 0f
        out[2] = -f0; out[6] = -f1; out[10] = -f2; out[14] = 0f
        out[3] = 0f;  out[7] = 0f;  out[11] = 0f;  out[15] = 1f
        translate(out, -eyeX, -eyeY, -eyeZ)
    }

    /** Transform a point by 4x4 matrix and perform perspective divide. */
    fun projectPoint(mvp: FloatArray, x: Float, y: Float, z: Float): Vec3f {
        val cx = mvp[0] * x + mvp[4] * y + mvp[8] * z + mvp[12]
        val cy = mvp[1] * x + mvp[5] * y + mvp[9] * z + mvp[13]
        val cz = mvp[2] * x + mvp[6] * y + mvp[10] * z + mvp[14]
        val cw = (mvp[3] * x + mvp[7] * y + mvp[11] * z + mvp[15]).coerceAtLeast(0.05f)
        return Vec3f(cx / cw, cy / cw, cz / cw)
    }

    fun transformNormal(model: FloatArray, nx: Float, ny: Float, nz: Float): Vec3f {
        val rx = model[0] * nx + model[4] * ny + model[8] * nz
        val ry = model[1] * nx + model[5] * ny + model[9] * nz
        val rz = model[2] * nx + model[6] * ny + model[10] * nz
        return Vec3f(rx, ry, rz).normalized()
    }
}
