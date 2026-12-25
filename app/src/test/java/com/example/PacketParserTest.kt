package com.example

import com.example.data.repository.VirusTotalRepository
import com.example.vpn.PacketParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PacketParserTest {

    @Test
    fun parsesIpv4UdpDnsQueryAndBuildsRefusedResponse() {
        // Construct minimal DNS query for "example.com"
        val dnsQuery = byteArrayOf(
            0x12, 0x34, // Tx ID
            0x01, 0x00, // Standard recursive query
            0x00, 0x01, // QDCOUNT = 1
            0x00, 0x00, // ANCOUNT = 0
            0x00, 0x00, // NSCOUNT = 0
            0x00, 0x00, // ARCOUNT = 0
            // QNAME: 7 "example" 3 "com" 0
            0x07, 'e'.code.toByte(), 'x'.code.toByte(), 'a'.code.toByte(), 'm'.code.toByte(), 'p'.code.toByte(), 'l'.code.toByte(), 'e'.code.toByte(),
            0x03, 'c'.code.toByte(), 'o'.code.toByte(), 'm'.code.toByte(),
            0x00,
            0x00, 0x01, // QTYPE = A
            0x00, 0x01  // QCLASS = IN
        )

        val totalLen = 20 + 8 + dnsQuery.size
        val ipPacket = ByteArray(totalLen)
        ipPacket[0] = 0x45.toByte()
        ipPacket[2] = ((totalLen ushr 8) and 0xFF).toByte()
        ipPacket[3] = (totalLen and 0xFF).toByte()
        ipPacket[9] = 17.toByte() // UDP
        // Src IP: 10.111.222.1
        ipPacket[12] = 10; ipPacket[13] = 111; ipPacket[14] = 222.toByte(); ipPacket[15] = 1
        // Dst IP: 8.8.8.8
        ipPacket[16] = 8; ipPacket[17] = 8; ipPacket[18] = 8; ipPacket[19] = 8
        // UDP src port 51234 -> dst port 53
        ipPacket[20] = (51234 ushr 8).toByte(); ipPacket[21] = (51234 and 0xFF).toByte()
        ipPacket[22] = 0; ipPacket[23] = 53
        val udpLen = 8 + dnsQuery.size
        ipPacket[24] = ((udpLen ushr 8) and 0xFF).toByte()
        ipPacket[25] = (udpLen and 0xFF).toByte()
        System.arraycopy(dnsQuery, 0, ipPacket, 28, dnsQuery.size)

        val parsedUdp = PacketParser.parseIpv4Udp(ipPacket, totalLen)
        assertNotNull(parsedUdp)
        assertEquals("10.111.222.1", parsedUdp!!.srcIp)
        assertEquals("8.8.8.8", parsedUdp.dstIp)
        assertEquals(53, parsedUdp.dstPort)

        val parsedDns = PacketParser.parseDnsQuery(parsedUdp.payload)
        assertNotNull(parsedDns)
        assertEquals("example.com", parsedDns!!.domain)

        val refused = PacketParser.buildDnsRefusedPayload(parsedUdp.payload)
        assertEquals(0x85.toByte(), refused[3]) // RCODE 5 REFUSED
        val responsePacket = PacketParser.buildIpv4UdpResponsePacket(parsedUdp, refused)
        assertTrue(responsePacket.size == totalLen)
    }

    @Test
    fun severityScoreReflectsMaliciousDetections() {
        val clean = VirusTotalRepository.computeSeverityScore(0, 0, 70, 15, 10)
        val suspicious = VirusTotalRepository.computeSeverityScore(1, 3, 60, 15, -5)
        val highRisk = VirusTotalRepository.computeSeverityScore(8, 2, 50, 15, -40)

        assertEquals(0, clean)
        assertTrue(suspicious in 20..59)
        assertTrue(highRisk >= 60)
    }
}
