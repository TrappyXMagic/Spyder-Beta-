package com.example.vpn

import java.net.InetAddress
import java.nio.ByteBuffer
import kotlin.math.min

data class ParsedIpv4UdpPacket(
    val srcIp: String,
    val dstIp: String,
    val srcPort: Int,
    val dstPort: Int,
    val ipHeaderLen: Int,
    val payload: ByteArray
)

data class ParsedDnsQuery(
    val transactionId: Int,
    val domain: String,
    val queryType: Int
)

data class ParsedIpv4TransportHeader(
    val protocol: Int, // 6 = TCP, 17 = UDP
    val srcIp: String,
    val dstIp: String,
    val srcPort: Int,
    val dstPort: Int,
    val seqNum: Long,
    val ackNum: Long
)

object PacketParser {

    fun parseIpv4TransportHeader(packet: ByteArray, length: Int): ParsedIpv4TransportHeader? {
        if (length < 28) return null
        val version = (packet[0].toInt() ushr 4) and 0x0F
        if (version != 4) return null
        val ihlBytes = (packet[0].toInt() and 0x0F) * 4
        if (ihlBytes < 20) return null
        val protocol = packet[9].toInt() and 0xFF
        if (protocol != 6 && protocol != 17) return null
        val minTransportLen = if (protocol == 6) 20 else 8
        if (length < ihlBytes + minTransportLen) return null

        val srcIp = formatIpv4(packet, 12)
        val dstIp = formatIpv4(packet, 16)
        val srcPort = ((packet[ihlBytes].toInt() and 0xFF) shl 8) or (packet[ihlBytes + 1].toInt() and 0xFF)
        val dstPort = ((packet[ihlBytes + 2].toInt() and 0xFF) shl 8) or (packet[ihlBytes + 3].toInt() and 0xFF)
        val seqNum = if (protocol == 6) readUInt32(packet, ihlBytes + 4) else 0L
        val ackNum = if (protocol == 6) readUInt32(packet, ihlBytes + 8) else 0L

        return ParsedIpv4TransportHeader(
            protocol = protocol,
            srcIp = srcIp,
            dstIp = dstIp,
            srcPort = srcPort,
            dstPort = dstPort,
            seqNum = seqNum,
            ackNum = ackNum
        )
    }

    fun buildIpv4TcpRstPacket(request: ParsedIpv4TransportHeader): ByteArray {
        val totalLen = 40 // 20-byte IPv4 + 20-byte TCP
        val out = ByteArray(totalLen)
        val buf = ByteBuffer.wrap(out)

        buf.put(0x45.toByte())
        buf.put(0x00.toByte())
        buf.putShort(totalLen.toShort())
        buf.putShort(0x0001.toShort())
        buf.putShort(0x4000.toShort())
        buf.put(64.toByte())
        buf.put(6.toByte()) // TCP
        buf.putShort(0.toShort())

        val srcBytes = InetAddress.getByName(request.dstIp).address
        val dstBytes = InetAddress.getByName(request.srcIp).address
        buf.put(srcBytes)
        buf.put(dstBytes)

        buf.putShort(request.dstPort.toShort())
        buf.putShort(request.srcPort.toShort())
        buf.putInt((request.ackNum and 0xFFFFFFFFL).toInt())
        buf.putInt(((request.seqNum + 1L) and 0xFFFFFFFFL).toInt())
        buf.put(0x50.toByte()) // Data offset 5 (20 bytes)
        buf.put(0x14.toByte()) // RST + ACK
        buf.putShort(0.toShort())
        buf.putShort(0.toShort())
        buf.putShort(0.toShort())

        val ipChecksum = computeChecksum(out, 0, 20)
        out[10] = ((ipChecksum ushr 8) and 0xFF).toByte()
        out[11] = (ipChecksum and 0xFF).toByte()

        val tcpChecksum = computeTransportChecksum(srcBytes, dstBytes, 6L, out, 20, 20)
        out[36] = ((tcpChecksum ushr 8) and 0xFF).toByte()
        out[37] = (tcpChecksum and 0xFF).toByte()

        return out
    }

    fun parseIpv4Udp(packet: ByteArray, length: Int): ParsedIpv4UdpPacket? {
        if (length < 28) return null
        val version = (packet[0].toInt() ushr 4) and 0x0F
        if (version != 4) return null

        val ihlBytes = (packet[0].toInt() and 0x0F) * 4
        if (ihlBytes < 20 || length < ihlBytes + 8) return null

        val protocol = packet[9].toInt() and 0xFF
        if (protocol != 17) return null // UDP = 17

        val srcIp = formatIpv4(packet, 12)
        val dstIp = formatIpv4(packet, 16)

        val srcPort = ((packet[ihlBytes].toInt() and 0xFF) shl 8) or (packet[ihlBytes + 1].toInt() and 0xFF)
        val dstPort = ((packet[ihlBytes + 2].toInt() and 0xFF) shl 8) or (packet[ihlBytes + 3].toInt() and 0xFF)
        val udpLength = ((packet[ihlBytes + 4].toInt() and 0xFF) shl 8) or (packet[ihlBytes + 5].toInt() and 0xFF)

        val payloadOffset = ihlBytes + 8
        val availablePayload = min(length - payloadOffset, (udpLength - 8).coerceAtLeast(0))
        if (availablePayload <= 0) return null

        val payload = packet.copyOfRange(payloadOffset, payloadOffset + availablePayload)
        return ParsedIpv4UdpPacket(
            srcIp = srcIp,
            dstIp = dstIp,
            srcPort = srcPort,
            dstPort = dstPort,
            ipHeaderLen = ihlBytes,
            payload = payload
        )
    }

    fun parseDnsQuery(dnsPayload: ByteArray): ParsedDnsQuery? {
        if (dnsPayload.size < 12) return null
        val txId = ((dnsPayload[0].toInt() and 0xFF) shl 8) or (dnsPayload[1].toInt() and 0xFF)
        val flags = ((dnsPayload[2].toInt() and 0xFF) shl 8) or (dnsPayload[3].toInt() and 0xFF)
        val isResponse = (flags and 0x8000) != 0
        if (isResponse) return null

        val qdCount = ((dnsPayload[4].toInt() and 0xFF) shl 8) or (dnsPayload[5].toInt() and 0xFF)
        if (qdCount < 1) return null

        val (domain, nextOffset) = readDnsName(dnsPayload, 12) ?: return null
        if (nextOffset + 4 > dnsPayload.size) return null

        val qType = ((dnsPayload[nextOffset].toInt() and 0xFF) shl 8) or (dnsPayload[nextOffset + 1].toInt() and 0xFF)
        return ParsedDnsQuery(
            transactionId = txId,
            domain = domain.lowercase(),
            queryType = qType
        )
    }

    fun extractDnsAnswerIps(dnsResponse: ByteArray): List<String> {
        if (dnsResponse.size < 12) return emptyList()
        val qdCount = ((dnsResponse[4].toInt() and 0xFF) shl 8) or (dnsResponse[5].toInt() and 0xFF)
        val anCount = ((dnsResponse[6].toInt() and 0xFF) shl 8) or (dnsResponse[7].toInt() and 0xFF)
        if (anCount == 0) return emptyList()

        var offset = 12
        repeat(qdCount) {
            val (_, next) = readDnsName(dnsResponse, offset) ?: return emptyList()
            offset = next + 4
            if (offset > dnsResponse.size) return emptyList()
        }

        val resolvedIps = mutableListOf<String>()
        repeat(anCount) {
            if (offset >= dnsResponse.size) return resolvedIps
            val (_, afterName) = readDnsName(dnsResponse, offset) ?: return resolvedIps
            offset = afterName
            if (offset + 10 > dnsResponse.size) return resolvedIps

            val rType = ((dnsResponse[offset].toInt() and 0xFF) shl 8) or (dnsResponse[offset + 1].toInt() and 0xFF)
            val rdLength = ((dnsResponse[offset + 8].toInt() and 0xFF) shl 8) or (dnsResponse[offset + 9].toInt() and 0xFF)
            offset += 10
            if (offset + rdLength > dnsResponse.size) return resolvedIps

            if (rType == 1 && rdLength == 4) {
                resolvedIps.add(formatIpv4(dnsResponse, offset))
            } else if (rType == 28 && rdLength == 16) {
                runCatching {
                    val addrBytes = dnsResponse.copyOfRange(offset, offset + 16)
                    InetAddress.getByAddress(addrBytes).hostAddress
                }.getOrNull()?.let { resolvedIps.add(it) }
            }
            offset += rdLength
        }
        return resolvedIps.distinct()
    }

    fun buildDnsRefusedPayload(queryPayload: ByteArray): ByteArray {
        if (queryPayload.size < 12) return queryPayload
        val reply = queryPayload.copyOf()
        // QR = 1, RD preserved, RA = 1, RCODE = 5 (REFUSED)
        reply[2] = ((reply[2].toInt() and 0x01) or 0x81).toByte()
        reply[3] = 0x85.toByte()
        reply[6] = 0
        reply[7] = 0
        reply[8] = 0
        reply[9] = 0
        reply[10] = 0
        reply[11] = 0
        return reply
    }

    fun buildIpv4UdpResponsePacket(
        requestPacket: ParsedIpv4UdpPacket,
        udpPayload: ByteArray
    ): ByteArray {
        val totalLen = 20 + 8 + udpPayload.size
        val out = ByteArray(totalLen)
        val buf = ByteBuffer.wrap(out)

        // IPv4 Header (20 bytes)
        buf.put(0x45.toByte()) // Version 4, IHL 5
        buf.put(0x00.toByte()) // TOS
        buf.putShort(totalLen.toShort())
        buf.putShort(0x0001.toShort()) // Identification
        buf.putShort(0x4000.toShort()) // Don't fragment
        buf.put(64.toByte()) // TTL
        buf.put(17.toByte()) // UDP
        buf.putShort(0.toShort()) // Header checksum placeholder

        val srcBytes = InetAddress.getByName(requestPacket.dstIp).address
        val dstBytes = InetAddress.getByName(requestPacket.srcIp).address
        buf.put(srcBytes)
        buf.put(dstBytes)

        // UDP Header (8 bytes)
        val udpLen = 8 + udpPayload.size
        buf.putShort(requestPacket.dstPort.toShort())
        buf.putShort(requestPacket.srcPort.toShort())
        buf.putShort(udpLen.toShort())
        buf.putShort(0.toShort()) // UDP checksum (optional in IPv4 = 0, computed below)
        buf.put(udpPayload)

        // Compute IPv4 header checksum
        val ipChecksum = computeChecksum(out, 0, 20)
        out[10] = ((ipChecksum ushr 8) and 0xFF).toByte()
        out[11] = (ipChecksum and 0xFF).toByte()

        // Compute UDP checksum with pseudo-header
        val udpChecksum = computeUdpChecksum(srcBytes, dstBytes, out, 20, udpLen)
        out[26] = ((udpChecksum ushr 8) and 0xFF).toByte()
        out[27] = (udpChecksum and 0xFF).toByte()

        return out
    }

    private fun readDnsName(buffer: ByteArray, startOffset: Int): Pair<String, Int>? {
        val labels = mutableListOf<String>()
        var offset = startOffset
        var jumped = false
        var endOffset = startOffset
        var safety = 0

        while (offset < buffer.size && safety < 64) {
            safety++
            val len = buffer[offset].toInt() and 0xFF
            if (len == 0) {
                if (!jumped) endOffset = offset + 1
                break
            }
            if ((len and 0xC0) == 0xC0) {
                if (offset + 1 >= buffer.size) return null
                val ptr = ((len and 0x3F) shl 8) or (buffer[offset + 1].toInt() and 0xFF)
                if (!jumped) endOffset = offset + 2
                offset = ptr
                jumped = true
            } else {
                offset++
                if (offset + len > buffer.size) return null
                labels.add(String(buffer, offset, len, Charsets.UTF_8))
                offset += len
                if (!jumped) endOffset = offset
            }
        }
        if (labels.isEmpty()) return null
        return labels.joinToString(".") to endOffset
    }

    private fun formatIpv4(data: ByteArray, offset: Int): String =
        "${data[offset].toInt() and 0xFF}.${data[offset + 1].toInt() and 0xFF}." +
            "${data[offset + 2].toInt() and 0xFF}.${data[offset + 3].toInt() and 0xFF}"

    private fun computeChecksum(data: ByteArray, offset: Int, length: Int): Int {
        var sum = 0L
        var i = offset
        val end = offset + length
        while (i < end - 1) {
            val word = ((data[i].toInt() and 0xFF) shl 8) or (data[i + 1].toInt() and 0xFF)
            sum += word
            i += 2
        }
        if (i < end) {
            sum += (data[i].toInt() and 0xFF) shl 8
        }
        while ((sum ushr 16) != 0L) {
            sum = (sum and 0xFFFF) + (sum ushr 16)
        }
        return (sum.inv() and 0xFFFF).toInt()
    }

    private fun readUInt32(data: ByteArray, offset: Int): Long =
        ((data[offset].toLong() and 0xFF) shl 24) or
            ((data[offset + 1].toLong() and 0xFF) shl 16) or
            ((data[offset + 2].toLong() and 0xFF) shl 8) or
            (data[offset + 3].toLong() and 0xFF)

    private fun computeTransportChecksum(
        srcIp: ByteArray,
        dstIp: ByteArray,
        protocol: Long,
        packet: ByteArray,
        transportOffset: Int,
        transportLen: Int
    ): Int {
        var sum = 0L
        for (i in 0 until 4 step 2) {
            sum += ((srcIp[i].toInt() and 0xFF) shl 8) or (srcIp[i + 1].toInt() and 0xFF)
            sum += ((dstIp[i].toInt() and 0xFF) shl 8) or (dstIp[i + 1].toInt() and 0xFF)
        }
        sum += protocol
        sum += transportLen.toLong()

        var i = transportOffset
        val end = transportOffset + transportLen
        while (i < end - 1) {
            val word = ((packet[i].toInt() and 0xFF) shl 8) or (packet[i + 1].toInt() and 0xFF)
            sum += word
            i += 2
        }
        if (i < end) {
            sum += (packet[i].toInt() and 0xFF) shl 8
        }
        while ((sum ushr 16) != 0L) {
            sum = (sum and 0xFFFF) + (sum ushr 16)
        }
        val result = (sum.inv() and 0xFFFF).toInt()
        return if (protocol == 17L && result == 0) 0xFFFF else result
    }

    private fun computeUdpChecksum(
        srcIp: ByteArray,
        dstIp: ByteArray,
        packet: ByteArray,
        udpOffset: Int,
        udpLen: Int
    ): Int = computeTransportChecksum(srcIp, dstIp, 17L, packet, udpOffset, udpLen)
}
