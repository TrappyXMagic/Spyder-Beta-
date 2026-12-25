package com.example

import com.example.firewall.FirewallPresets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FirewallPresetsTest {

    @Test
    fun allPresetsParseValidPortRanges() {
        assertTrue(FirewallPresets.ALL.size >= 4)
        val ids = FirewallPresets.ALL.map { it.id }.toSet()
        assertTrue("file_transfer" in ids)
        assertTrue("screenshare_casting" in ids)
        assertTrue("known_trojans" in ids)
        assertTrue("known_spyware" in ids)

        FirewallPresets.ALL.forEach { preset ->
            val ranges = FirewallPresets.parsePortRanges(preset.portsSpec)
            assertTrue("Preset ${preset.id} should have valid port ranges", ranges.isNotEmpty())
            ranges.forEach { r ->
                assertTrue(r.first in 1..65535 && r.last in 1..65535)
            }
        }
    }

    @Test
    fun validateDomainIpAndPortTargets() {
        val (domain, domainErr) = FirewallPresets.validateTarget("HTTPS://Tracker.Example.COM/path", "DOMAIN")
        assertNull(domainErr)
        assertEquals("tracker.example.com", domain)

        val (badDomain, badDomainErr) = FirewallPresets.validateTarget("not a domain", "DOMAIN")
        assertNull(badDomain)
        assertNotNull(badDomainErr)

        val (ip, ipErr) = FirewallPresets.validateTarget("203.0.113.5", "IP")
        assertNull(ipErr)
        assertEquals("203.0.113.5", ip)

        val (badIp, badIpErr) = FirewallPresets.validateTarget("999.1.2.3", "IP")
        assertNull(badIp)
        assertNotNull(badIpErr)

        val (ports, portErr) = FirewallPresets.validateTarget("22, 5903-5900, 8080", "PORT")
        assertNull(portErr)
        assertEquals("22,5900-5903,8080", ports)

        val (badPort, badPortErr) = FirewallPresets.validateTarget("0,99999", "PORT")
        assertNull(badPort)
        assertNotNull(badPortErr)
    }
}
