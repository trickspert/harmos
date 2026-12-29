package onemony

import kotlin.test.Test
import kotlin.test.assertEquals

class AccountTest {
    @Test fun join() {
        val page = "https://id7.cloud.huawei.com/CAS/portal/userRegister/regbyemail.html?reqClientType=7&loginChannel=7000000"
        assertEquals("$page&countryCode=us&lang=en-us", Account.join("US", "en-US"))
        // nothing known, and nothing that is no country or language gets into the address
        assertEquals(page, Account.join("", "")); assertEquals("$page&lang=ja", Account.join("U&x=1", "ja")); assertEquals("$page&countryCode=de", Account.join("DE", "de DE"))
    }
}
