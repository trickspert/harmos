package app.onemony

import android.content.Context
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import onemony.*

/** Onemony's texts in the user's language, out of strings.xml in res/values and res/values-* (docs/translating.md). */
class Say(private val c: Context) {
    operator fun invoke(@StringRes id: Int, vararg x: Any?): String = if (x.isEmpty()) c.getString(id) else c.getString(id, *x)
    /** A text that depends on a number: "1 file", "2 files". The number is its first value. */
    fun count(@PluralsRes id: Int, n: Int, vararg x: Any?): String = c.resources.getQuantityString(id, n, n, *x)
}

// What the things of the shared part are called.
@get:StringRes val Stage.text get() = when (this) {
    Stage.OFF -> R.string.off_words
    Stage.PREPARE -> R.string.preparing_files
    Stage.INIT -> R.string.starting_init
    Stage.SERVICES -> R.string.starting_services
    Stage.GRAPHICS -> R.string.starting_graphics
    Stage.PICTURE -> R.string.first_picture
    Stage.READY -> R.string.running
    Stage.STOPPING -> R.string.switching_off
    Stage.RECOVERY -> R.string.recovery
}
@get:StringRes val Upgrade.Part.text get() = when (this) {
    Upgrade.Part.CONVERT -> R.string.converting_the_container
    Upgrade.Part.KEEP -> R.string.keeping_the_firmwares_originals
    Upgrade.Part.FILES -> R.string.replacing_system_files
    Upgrade.Part.LIBRARY -> R.string.adapting_harmonyos_libraries
    Upgrade.Part.RECOVERY -> R.string.replacing_the_recoverys_files
}
@get:StringRes val Identity.Field.text get() = when (key) {
    "device.name" -> R.string.product_name
    "device.model" -> R.string.model
    "device.brand" -> R.string.brand
    "device.maker" -> R.string.manufacturer
    "device.hardware" -> R.string.hardware_version
    Identity.SERIAL -> R.string.serial_number
    else -> error(key)
}
@get:StringRes val Look.text get() = when (id) {
    "off" -> R.string.as_the_camera_sees_it
    "natural" -> R.string.natural
    "vivid" -> R.string.vivid
    "bright" -> R.string.bright
    "film" -> R.string.film
    else -> error(id)
}
