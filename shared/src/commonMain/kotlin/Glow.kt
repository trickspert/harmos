package onemony

/**
 * How bright the panel is to be, when HarmonyOS says it (D_LIGHT, protocol/disp.h). Its numbers belong to the panel it was made for. What they mean there stands in its own table
 * (sys_prod/etc/display/brightness_config/brightness_curve_config.json of a Pura 70 Pro+: steps of 255 and candela per square metre), and the phone's panel is set to the same light.
 */
object Glow {
    /** What HarmonyOS asks for with its slider at the end, and in the sun. */
    const val FULL = 57284; const val SUN = 65535
    private val STEPS = floatArrayOf(0f, 1f, 19f, 255f); private val NITS = floatArrayOf(0f, 2f, 20f, 600f)
    /** The light of Samsung's panels for what its compositor is told, 0 to 1, on one that reaches PEAK times its ordinary brightness. Measured by OneOS (patches/OneOSPanelBacklight.smali) in One UI's own log; above it rises evenly. */
    private const val PEAK = 5.2980394f; private const val RISE = 3.775e-4f
    private val LIGHT = floatArrayOf(0f, 2f, 5f, 10.4f, 20f, 40f, 60f, 100f, 170f, 250f, 400f, 520f); private val TOLD = floatArrayOf(0f, .002406f, .005015f, .008891f, .015279f, .026566f, .03701f, .054391f, .082069f, .110574f, .158918f, .196299f)
    private fun between(x: Float, a: FloatArray, b: FloatArray): Float { if (x <= a[0]) return b[0]; for (i in 1 until a.size) if (x <= a[i]) return b[i - 1] + (b[i] - b[i - 1]) * (x - a[i - 1]) / (a[i] - a[i - 1]); return b.last() }

    /** Candela per square metre. */
    fun nits(value: Int): Float = if (value <= FULL) between(value * 255f / FULL, STEPS, NITS) else 600 + 1000f * (minOf(value, SUN) - FULL) / (SUN - FULL)

    /** What Android's compositor is to be told, 0 to 1. `reach`: how many times its ordinary brightness a Samsung's panel can have (Android names it brightnessMaximum); 0: another maker's, or not known. Never quite dark: a screen that is off is told in another way. */
    fun panel(value: Int, reach: Float): Float { if (reach < 1.5f || reach > 8f) return (value.toFloat() / FULL).coerceIn(.01f, 1f)
        val n = nits(value); return ((if (n <= LIGHT.last()) between(n, LIGHT, TOLD) else TOLD.last() + (n - LIGHT.last()) * RISE) * PEAK / reach).coerceIn(.0026f, 1f) }
}
