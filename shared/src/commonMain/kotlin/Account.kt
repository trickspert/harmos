package onemony

/** Huawei's page for a new HUAWEI ID with an email address. Its login servers are shared out by country (global_local_configuration.json of the HuaweiID app, "siteId"); a page for the wrong one leads on to the right one. */
object Account {
    private const val JOIN = "/CAS/portal/userRegister/regbyemail.html"
    /** The page, in the country's own name if it is known, and in this language. */
    fun join(country: String, language: String): String { val at = country.lowercase().takeIf { Regex("[a-z]{2}").matches(it) }; val lang = language.lowercase().takeIf { Regex("[a-z]{2,3}(-[a-z0-9]{2,8})*").matches(it) }
        return "https://id7.cloud.huawei.com$JOIN?reqClientType=7&loginChannel=7000000" + (if (at != null) "&countryCode=$at" else "") + if (lang != null) "&lang=$lang" else "" }
}
