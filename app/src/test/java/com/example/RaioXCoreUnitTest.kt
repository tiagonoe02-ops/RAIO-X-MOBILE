package com.example

import com.example.data.catalog.CarrierCatalog
import com.example.data.security.TargetValidator
import com.example.data.security.VpnConfigParser
import com.example.diagnostics.PayloadLabEngine
import com.example.domain.model.PayloadPattern
import com.example.domain.model.VpnProtocolType
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RaioXCoreUnitTest {

    @Test
    fun `target validator accepts valid hosts and rejects invalid ones`() {
        assertTrue(TargetValidator.validateHost("cloudflare.com").isValid)
        assertTrue(TargetValidator.validateHost("1.1.1.1").isValid)
        assertTrue(TargetValidator.validateHost("https://example.org/path").isValid)
        assertFalse(TargetValidator.validateHost("").isValid)
        assertFalse(TargetValidator.validateHost("bad host name!!").isValid)
        assertTrue(TargetValidator.validatePort(443))
        assertFalse(TargetValidator.validatePort(0))
        assertFalse(TargetValidator.validatePort(70000))
    }

    @Test
    fun `secret redaction hides private keys and passwords`() {
        val raw = "PrivateKey = AbCdEfGhIjKlMnOpQrStUvWxYz123456 password=supersecret"
        val redacted = TargetValidator.redactSecrets(raw)
        assertFalse(redacted.contains("AbCdEfGhIjKlMnOpQrStUvWxYz123456"))
        assertFalse(redacted.contains("supersecret"))
        assertTrue(redacted.contains("[REDACTADO]"))
    }

    @Test
    fun `vpn config parser parses WireGuard and OpenVPN profiles`() {
        val wgConf = """
            [Interface]
            PrivateKey = c2VjcmV0S2V5MTIzNDU2Nzg5MA==
            Address = 10.10.0.2/32
            DNS = 1.1.1.1

            [Peer]
            PublicKey = cHVibGljS2V5MTIzNDU2Nzg5MA==
            AllowedIPs = 0.0.0.0/0
            Endpoint = vpn.example.com:51820
        """.trimIndent()
        val wgResult = VpnConfigParser.parse(wgConf, "LabWG")
        assertTrue(wgResult.isSuccess)
        val wg = wgResult.getOrThrow()
        assertEquals(VpnProtocolType.WIREGUARD, wg.protocol)
        assertEquals("vpn.example.com", wg.endpointHost)
        assertEquals(51820, wg.endpointPort)

        val ovpnConf = """
            client
            dev tun
            proto tcp
            remote gateway.example.org 443
        """.trimIndent()
        val ovpnResult = VpnConfigParser.parse(ovpnConf, "LabOVPN")
        assertTrue(ovpnResult.isSuccess)
        val ovpn = ovpnResult.getOrThrow()
        assertEquals(VpnProtocolType.OPENVPN_TCP, ovpn.protocol)
        assertEquals("gateway.example.org", ovpn.endpointHost)
        assertEquals(443, ovpn.endpointPort)
    }

    @Test
    fun `payload lab generates patterns computes sha256 and hex dump`() {
        val engine = PayloadLabEngine(OkHttpClient())
        val zeros = engine.generatePayload(PayloadPattern.ZERO_BYTES, 128)
        assertEquals(128, zeros.size)
        assertTrue(zeros.all { it == 0.toByte() })

        val ff = engine.generatePayload(PayloadPattern.FF_BYTES, 64)
        assertEquals(64, ff.size)
        assertTrue(ff.all { it == 0xFF.toByte() })

        val hash = engine.sha256Hex("RAIO-X".toByteArray(Charsets.UTF_8))
        assertEquals(64, hash.length)

        val hex = engine.formatHexDump(byteArrayOf(0x41, 0x42, 0x00, 0xFF.toByte()), 16)
        assertTrue(hex.contains("41 42 00 FF"))
        assertTrue(hex.contains("AB.."))
    }

    @Test
    fun `carrier catalog matches Mozambique operators accurately`() {
        assertEquals("vodacom_mz", CarrierCatalog.matchCarrierId("Vodacom", "64304"))
        assertEquals("movitel", CarrierCatalog.matchCarrierId("Movitel", "64303"))
        assertEquals("tmcel", CarrierCatalog.matchCarrierId("Tmcel", "64301"))
        assertNotNull(CarrierCatalog.matchCarrierId("vodacom mz", null))
    }
}
