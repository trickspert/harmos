package onemony

/** The settings of one device (or of the app) as lines "key=value", in a file that Onemony writes and the runtime's process reads. Unknown keys are kept. */
class Settings(text: String = "") {
    private val map = LinkedHashMap<String, String>()

    init {
        for (l in text.lines()) {
            val i = l.indexOf('=')
            if (i > 0 && !l.startsWith("#")) map[l.substring(0, i).trim()] = l.substring(i + 1).trim()
        }
    }

    operator fun get(k: String): String = map[k] ?: DEFAULTS[k] ?: ""
    operator fun set(k: String, v: String) {
        val c = v.filter { it >= ' ' }.trim()
        if (c == (DEFAULTS[k] ?: "")) map.remove(k) else map[k] = c
    }

    fun has(k: String) = map.containsKey(k)
    fun on(k: String) = get(k) == "1"
    fun number(k: String, or: Int) = get(k).toIntOrNull() ?: or
    val keys: Set<String> get() = map.keys.toSet()

    /** The computer's HarmonyOS lies on its side and has a desktop with windows. */
    val pc get() = get(KIND) == "pc"
    override fun toString() = map.entries.joinToString("") { "${it.key}=${it.value}\n" }

    companion object {
        const val NAME = "name"; const val KIND = "kind"
        /** The folder whose system files this device uses; empty: its own. */
        const val BASE = "base"
        const val AWAKE = "screen.awake"; const val CAMERA = "camera.on"; const val MIC = "mic.on"; const val LOOK = "camera.look"; const val STRENGTH = "camera.strength"
        const val SIZE = "pc.size"; const val FULL = "pc.full"; const val VOLUME = "volume.keys"; const val OVERLAY = "overlay"; const val ZONE = "zone"
        /** How rich HarmonyOS draws glass: 0 all of it, 1 less, 2 the least, "firmware" what this model has of itself. */
        const val GLASS = "glass"
        const val HDR = "hdr"
        /** The setup guide without what can be done later (Guide.kt). */
        const val BRIEF = "setup.brief"
        /** The country HarmonyOS lies in, two letters, if it was chosen here; empty: HarmonyOS' own affair. HUAWEI ID's login page goes by it (drivers/helpers/region.c). */
        const val REGION = "region"
        /** HarmonyOS' own log is written to a file all the time (Journal.kt). */
        const val JOURNAL = "log.all"
        const val NET = "net.mode"; const val WIFI = "net.wifi"
        // of the app itself
        const val LAST = "last"; const val SETUP = "setup"
        /** In the place of Android's home screen (Front.kt): the start of the phone in which HarmonyOS was last started from there, and the home screen from before. */
        const val BEGUN = "front.begun"; const val ANDROID = "front.android"
        /** The phone gave this app root once (Takeover.kt). */
        const val ROOT = "root"
        /** What opens the menu over HarmonyOS: "swipe" (three fingers), "button" (on the screen), "both". */
        const val MENU = "menu"
        /** Whether GitHub is asked for a new Onemony at the start; the version the user has put off, and the last one a notification told of. */
        const val CHECK = "update.check"; const val LATER = "update.later"; const val TOLD = "update.told"

        val DEFAULTS = mapOf(
            KIND to "phone", AWAKE to "1", CAMERA to "1", MIC to "1", LOOK to "natural", STRENGTH to "100", SIZE to "600", FULL to "1", VOLUME to "1",
            OVERLAY to "0", GLASS to "0", HDR to "0", BRIEF to "1", JOURNAL to "0", NET to "auto", MENU to "swipe", CHECK to "1",
        )
    }
}
