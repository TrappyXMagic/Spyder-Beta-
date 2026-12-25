package com.example.firewall

import java.net.Inet4Address
import java.net.InetAddress

data class FirewallPreset(
    val id: String,
    val title: String,
    val category: String,
    val description: String,
    val portsSpec: String,
    val portSummary: String
)

object FirewallPresets {

    const val SOURCE_PREFIX = "PRESET:"

    val ALL: List<FirewallPreset> = listOf(
        FirewallPreset(
            id = "file_transfer",
            title = "SSH, Telnet, FTP & File Transfer",
            category = "TRANSFER",
            description = "Blocks remote shell logins and file transfer protocols (FTP, SFTP, SSH, Telnet, TFTP, SMB, rsync, FTPS, NFS, iSCSI).",
            portsSpec = "20,21,22,23,69,115,139,445,873,989,990,2049,3260",
            portSummary = "20, 21, 22, 23, 69, 115, 139, 445, 873, 989-990, 2049, 3260"
        ),
        FirewallPreset(
            id = "screenshare_casting",
            title = "Screenshare & Casting",
            category = "CASTING",
            description = "Blocks screen mirroring, casting, and remote desktop streams (AirPlay, Chromecast, Miracast, RTSP, DLNA, VNC, RDP, TeamViewer, AnyDesk).",
            portsSpec = "554,1900,1935,2869,3389,5353,5500,5900-5903,5938,6568,7000,7001,7070,7100,7236,8008-8010,8554,49152",
            portSummary = "554, 1900, 1935, 2869, 3389, 5353, 5500, 5900-5903, 5938, 6568, 7000-7001, 7070, 7100, 7236, 8008-8010, 8554, 49152"
        ),
        FirewallPreset(
            id = "known_trojans",
            title = "Known Trojan & RAT Ports",
            category = "TROJAN",
            description = "Blocks common trojan, RAT, and botnet C2 ports including Back Orifice, SubSeven, NetBus, Meterpreter default, and IRC bot channels.",
            portsSpec = "1080,1243,1337,1444,1999,2745,3127,3128,4444,5554,6660-6669,6697,6711,9996,12345,12346,20034,27374,31337,54320,65506",
            portSummary = "1080, 1243, 1337, 1444, 1999, 2745, 3127-3128, 4444, 5554, 6660-6669, 6697, 6711, 9996, 12345-12346, 20034, 27374, 31337, 54320, 65506"
        ),
        FirewallPreset(
            id = "known_spyware",
            title = "Known Spyware & Remote Monitoring",
            category = "SPYWARE",
            description = "Blocks common spyware, covert admin, X11 forwarding, SOCKS/Tor relay, and remote monitoring ports (Radmin, pcAnywhere, DameWare, etc.).",
            portsSpec = "1719,1720,2001,3456,3700,4000,4899,5050,5631,5632,6000,6129,7777,8081,8888,9001,9050,9999,10000,15118,26000,40421",
            portSummary = "1719-1720, 2001, 3456, 3700, 4000, 4899, 5050, 5631-5632, 6000, 6129, 7777, 8081, 8888, 9001, 9050, 9999-10000, 15118, 26000, 40421"
        ),
        FirewallPreset(
            id = "p2p_torrents",
            title = "P2P & Torrent Traffic",
            category = "P2P",
            description = "Blocks BitTorrent, tracker, and legacy peer-to-peer file sharing ports.",
            portsSpec = "4662,4672,6881-6889,6969,51413",
            portSummary = "4662, 4672, 6881-6889, 6969, 51413"
        ),
        FirewallPreset(
            id = "legacy_mail_dir",
            title = "Unencrypted Legacy Mail & Shell",
            category = "LEGACY",
            description = "Blocks cleartext SMTP, POP3, IMAP, LDAP, and rlogin/rsh ports to reduce plaintext credential exposure.",
            portsSpec = "25,110,143,389,512-514",
            portSummary = "25, 110, 143, 389, 512-514"
        )
    )

    fun sourceKey(preset: FirewallPreset): String = "$SOURCE_PREFIX${preset.id}"

    fun parsePortRanges(spec: String): List<IntRange> {
        val ranges = mutableListOf<IntRange>()
        spec.split(",").forEach { raw ->
            val token = raw.trim()
            if (token.isEmpty()) return@forEach
            if (token.contains("-")) {
                val parts = token.split("-")
                if (parts.size == 2) {
                    val start = parts[0].trim().toIntOrNull()
                    val end = parts[1].trim().toIntOrNull()
                    if (start != null && end != null && start in 1..65535 && end in 1..65535) {
                        ranges.add(minOf(start, end)..maxOf(start, end))
                    }
                }
            } else {
                val port = token.toIntOrNull()
                if (port != null && port in 1..65535) {
                    ranges.add(port..port)
                }
            }
        }
        return ranges
    }

    fun normalizePortSpec(spec: String): String? {
        val ranges = parsePortRanges(spec)
        if (ranges.isEmpty()) return null
        return ranges.joinToString(",") { r ->
            if (r.first == r.last) "${r.first}" else "${r.first}-${r.last}"
        }
    }

    fun isValidIpv4(ip: String): Boolean {
        val parts = ip.trim().split(".")
        if (parts.size != 4) return false
        return parts.all { part ->
            val num = part.toIntOrNull()
            num != null && num in 0..255
        }
    }

    fun isValidIp(ip: String): Boolean {
        val trimmed = ip.trim()
        if (trimmed.isEmpty()) return false
        if (isValidIpv4(trimmed)) return true
        // Basic IPv6 sanity check without DNS lookup on main thread
        if (trimmed.contains(":")) {
            return runCatching {
                val addr = InetAddress.getByName(trimmed)
                addr !is Inet4Address
            }.getOrDefault(false)
        }
        return false
    }

    private val DOMAIN_REGEX = Regex("^(?:[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?\\.)+[a-zA-Z]{2,}$")

    fun normalizeDomain(input: String): String {
        return input.trim()
            .lowercase()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .substringBefore(":")
            .trimEnd('.')
    }

    fun validateTarget(rawTarget: String, targetType: String): Pair<String?, String?> {
        return when (targetType.uppercase()) {
            "DOMAIN" -> {
                val clean = normalizeDomain(rawTarget)
                if (clean.isBlank() || !DOMAIN_REGEX.matches(clean)) {
                    null to "Enter a valid domain (e.g. tracker.example.com)."
                } else {
                    clean to null
                }
            }
            "IP" -> {
                val clean = rawTarget.trim()
                if (!isValidIp(clean)) {
                    null to "Enter a valid IPv4 or IPv6 address (e.g. 203.0.113.5)."
                } else {
                    clean to null
                }
            }
            "PORT" -> {
                val normalized = normalizePortSpec(rawTarget)
                if (normalized == null) {
                    null to "Enter a valid port, list, or range between 1 and 65535 (e.g. 22 or 5900-5903)."
                } else {
                    normalized to null
                }
            }
            else -> null to "Unsupported rule type."
        }
    }
}
