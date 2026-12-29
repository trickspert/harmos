package droidmony

/**
 * HarmonyOS' setup guide (com.huawei.hmos.hwstartupguide). Its pages are a list in the app, and /sys_prod/etc/oobe/oobe_page.json may take some out of it; that is Huawei's own way of making a guide for a model.
 * The names are those of page_configs.json in the guide of the Pura 70 Pro+, 7.0.0.107.
 */
object Guide {
    /** The anti-theft lock and the recovery keys ask Huawei's own trusted apps, which this system does not have. */
    val never = listOf("activation_lock", "activation_lock_fail", "recover_key", "recovery_key_cloud")
    /** What can be done later in HarmonyOS' own settings and apps: only pages that other apps put into the guide, none of the guide's own. Language, region, the terms, data and privacy, and the assistant stay. */
    val later = listOf("ring", "verify_pass_word", "edm", "edm_provisioning", "wlan", "sim", "force_upgrade", "device_protection_statement", "parent_protection", "account_login", "clouddrive", "wallet", "location_service", "data_import_ability", "luoshu")
    /** The computer's guide has pages of its own that nobody has looked at here, so it stays whole. */
    fun file(s: Settings) = (if (s.on(Settings.BRIEF) && !s.pc) never + later else never).joinToString(",", "[", "]\n") { "{\"key\":\"$it\",\"action\":\"delete\"}" }
}
