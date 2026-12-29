package app.onemony.ui

import android.content.Context
import android.telephony.TelephonyManager
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import app.onemony.*
import app.onemony.R
import onemony.*
import java.util.Locale

/** The country this phone is at home in, two letters: its SIM card's, otherwise the one of Android's language. Empty when nothing says so. */
fun homeland(c: Context): String { val sim = try { c.getSystemService(TelephonyManager::class.java)?.simCountryIso ?: "" } catch (_: RuntimeException) { "" }; return listOf(sim, Locale.getDefault().country).map { it.uppercase(Locale.ROOT) }.firstOrNull { Regex("[A-Z]{2}").matches(it) } ?: "" }
fun countryName(code: String): String = Locale("", code).displayCountry.ifEmpty { code }

/** HUAWEI ID without a Chinese phone number. Its login page goes by the country HarmonyOS lies in, and new accounts for an email address are made on Huawei's website. Nothing of an account passes through Onemony. */
@Composable fun AccountPage(d: Device, back: () -> Unit) { val l = LocalLive.current; val c = LocalContext.current; val home = remember { homeland(c) }; val at = d.conf[Settings.REGION]; val offer = at.ifEmpty { home }
    Page("HUAWEI ID", back, d.name) { p -> Column(p) {
        Group(t(R.string.without_a_chinese_number), t(R.string.login_goes_by_the_country)) {
            if (offer.isNotEmpty() && offer != "CN") switch(R.drawable.ic_home, l.t(R.string.harmonyos_in_my_country), l.t(R.string.country_next_start, countryName(offer)), at.isNotEmpty()) { l.set(d.id, Settings.REGION, if (it) offer else "") }
            tap(R.drawable.ic_open_in_new, l.t(R.string.create_a_huawei_id), l.t(R.string.on_huaweis_website)) { web(c, Account.join(offer, Locale.getDefault().toLanguageTag())) }
            info(R.drawable.ic_key, l.t(R.string.then_log_in), l.t(R.string.at_the_top_of_settings)) }
        Group("AppGallery") { info(R.drawable.ic_info, l.t(R.string.opens_but_no_downloads), l.t(R.string.appgallery_wants_a_certificate)) }
    } } }
