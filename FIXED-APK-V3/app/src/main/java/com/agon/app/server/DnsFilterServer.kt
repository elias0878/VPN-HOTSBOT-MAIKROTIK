package com.agon.app.server

import com.agon.app.data.ConfigRepository
import com.agon.app.model.RestrictionType
import com.agon.app.root.IptablesController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.SocketTimeoutException
import java.util.Locale

/**
 * Per-client DNS sinkhole (UDP 5353) for DOMAIN / KEYWORD restrictions.
 * Only clients with active domain/keyword restrictions are DNAT-ed here by iptables,
 * so the average device pays zero DNS proxy cost. Works for both HTTP and HTTPS without MITM.
 */
class DnsFilterServer(private val configRepository: ConfigRepository) {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var socket: DatagramSocket? = null
    private var job: Job? = null

    val isRunning: Boolean get() = socket?.isClosed == false

    fun start() {
        if (isRunning) return
        job = scope.launch {
            val s = try {
                DatagramSocket(null).apply {
                    reuseAddress = true
                    bind(InetSocketAddress("0.0.0.0", IptablesController.DNS_FILTER_PORT))
                    soTimeout = 1000
                }
            } catch (e: Exception) { return@launch }
            socket = s
            val buf = ByteArray(2048)
            while (isActive && !s.isClosed) {
                try {
                    val incoming = DatagramPacket(buf, buf.size)
                    s.receive(incoming)
                    val data = incoming.data.copyOf(incoming.length)
                    val packet = DatagramPacket(data, data.size, incoming.socketAddress)
                    handlePacket(s, packet)
                } catch (e: SocketTimeoutException) {
                    // Idle tick - keeps coroutine responsive to cancellation with no CPU burn
                } catch (e: Exception) {
                    break
                }
            }
            socket = null
        }
    }

    fun stop() {
        try { socket?.close() } catch (e: Exception) {}
        job?.cancel()
        socket = null
    }

    private fun handlePacket(server: DatagramSocket, packet: DatagramPacket) {
        val data = packet.data
        if (data.size < 17 || (data[2].toInt() and 0x80) != 0) return
        val parsed = parseQuestion(data) ?: return
        val clientIp = packet.address.hostAddress ?: return
        val restrictions = configRepository.restrictionsFor(clientIp)

        val blocked = restrictions.any { r ->
            when (r.type) {
                RestrictionType.DOMAIN -> {
                    val t = r.target.lowercase(Locale.ROOT).trimStart('.')
                    parsed.domain == t || parsed.domain.endsWith(".$t")
                }
                RestrictionType.KEYWORD -> parsed.domain.contains(r.target.lowercase(Locale.ROOT))
                else -> false
            }
        }

        val response = if (blocked) {
            buildSinkholeResponse(data, parsed)
        } else {
            forwardQuery(data)
        }
        if (response != null) {
            try {
                server.send(DatagramPacket(response, response.size, packet.socketAddress))
            } catch (e: Exception) {}
        }
    }

    private data class DnsQuestion(val domain: String, val qEnd: Int)

    private fun parseQuestion(data: ByteArray): DnsQuestion? {
        var pos = 12
        val labels = mutableListOf<String>()
        var jumps = 0
        while (pos < data.size && jumps++ < 64) {
            val len = data[pos].toInt() and 0xFF
            if (len == 0) { pos++; break }
            pos++
            if (pos + len > data.size) return null
            labels.add(String(data, pos, len, Charsets.US_ASCII))
            pos += len
        }
        if (pos + 4 > data.size || labels.isEmpty()) return null
        return DnsQuestion(labels.joinToString(".").lowercase(Locale.ROOT), pos + 4)
    }

    /** Builds a valid DNS response with a single A record pointing to 0.0.0.0. */
    private fun buildSinkholeResponse(query: ByteArray, q: DnsQuestion): ByteArray {
        val out = ByteArray(q.qEnd + 16)
        query.copyInto(out, 0, 0, q.qEnd)
        out[2] = 0x81.toByte() // QR=1, RD=1
        out[3] = 0x80.toByte() // RA=1, rcode=0
        out[6] = 0x00; out[7] = 0x01 // QDCOUNT=1
        out[8] = 0x00; out[9] = 0x01 // ANCOUNT=1
        var p = q.qEnd
        out[p++] = 0xC0.toByte(); out[p++] = 0x0C.toByte() // pointer to question name
        out[p++] = 0x00; out[p++] = 0x01 // TYPE=A
        out[p++] = 0x00; out[p++] = 0x01 // CLASS=IN
        out[p++] = 0x00; out[p++] = 0x00; out[p++] = 0x00; out[p++] = 0x1E // TTL=30s
        out[p++] = 0x00; out[p++] = 0x04 // RDLENGTH=4
        out[p++] = 0; out[p++] = 0; out[p++] = 0; out[p++] = 0 // 0.0.0.0
        return out.copyOf(p)
    }

    private fun forwardQuery(query: ByteArray): ByteArray? {
        val upstreams = listOf("1.1.1.1", "8.8.8.8", "9.9.9.9")
        for (host in upstreams) {
            val client = try {
                DatagramSocket(0).apply { soTimeout = 1500 }
            } catch (e: Exception) { continue }
            try {
                val dest = InetSocketAddress(InetAddress.getByName(host), 53)
                client.send(DatagramPacket(query, query.size, dest))
                val reply = DatagramPacket(ByteArray(2048), 2048)
                client.receive(reply)
                return reply.data.copyOf(reply.length)
            } catch (e: Exception) {
                // try next upstream
            } finally {
                client.close()
            }
        }
        return null
    }
}
