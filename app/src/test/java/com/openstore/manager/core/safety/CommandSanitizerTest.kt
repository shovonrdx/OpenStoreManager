package com.openstore.manager.core.safety

import com.openstore.manager.domain.model.DnsPresets
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandSanitizerTest {

    @Test
    fun `rejects shell metacharacters in package names`() {
        assertFalse(CommandSanitizer.isValidPackageName("com.example.app; rm -rf /"))
        assertFalse(CommandSanitizer.isValidPackageName("com.example.\$(id)"))
        assertFalse(CommandSanitizer.isValidPackageName("com.example.`whoami`"))
        assertFalse(CommandSanitizer.isValidPackageName("com.example.app && reboot"))
        assertFalse(CommandSanitizer.isValidPackageName("singleword"))
        assertTrue(CommandSanitizer.isValidPackageName("org.fossify.phone"))
        assertTrue(CommandSanitizer.isValidPackageName("com.google.android.apps.messaging"))
    }

    @Test
    fun `validates all built-in private dns hostnames and rejects injections`() {
        DnsPresets.ALL.mapNotNull { it.hostname }.forEach { host ->
            assertTrue("Expected valid DNS host: $host", CommandSanitizer.isValidDnsHostname(host))
        }
        assertFalse(CommandSanitizer.isValidDnsHostname("one.one.one.one; id"))
        assertFalse(CommandSanitizer.isValidDnsHostname("https://one.one.one.one"))
        assertFalse(CommandSanitizer.isValidDnsHostname("bad host name"))
    }

    @Test
    fun `builds strictly parameterized argv arrays`() {
        val disableCmd = CommandSanitizer.buildDisableForUser0Command("com.google.android.youtube")
        assertArrayEquals(
            arrayOf("pm", "disable-user", "--user", "0", "com.google.android.youtube"),
            disableCmd
        )

        val dnsCmd = CommandSanitizer.buildSetPrivateDnsSpecifierCommand("dns.adguard-dns.com")
        assertArrayEquals(
            arrayOf("settings", "put", "global", "private_dns_specifier", "dns.adguard-dns.com"),
            dnsCmd
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `throws on unsafe permission injection attempt`() {
        CommandSanitizer.buildGrantPermissionCommand("org.fossify.phone", "android.permission.CALL_PHONE; reboot")
    }
}
