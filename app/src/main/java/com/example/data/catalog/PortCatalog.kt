package com.example.data.catalog

import com.example.domain.model.PortInfo

object PortCatalog {
    val tcpPorts: List<PortInfo> = listOf(
        PortInfo(20, "TCP", "FTP-Data", "Transferência", "Canal de dados FTP tradicional (sem encriptação)."),
        PortInfo(21, "TCP", "FTP", "Transferência", "Canal de controlo FTP. Prefira SFTP/FTPS."),
        PortInfo(22, "TCP", "SSH", "Acesso Remoto", "Shell segura encriptada para administração."),
        PortInfo(25, "TCP", "SMTP", "Email", "Encaminhamento de correio entre servidores (frequentemente bloqueado em redes móveis)."),
        PortInfo(53, "TCP", "DNS", "Resolução", "Consultas DNS sobre TCP (respostas grandes/AXFR)."),
        PortInfo(80, "TCP", "HTTP", "Web", "Tráfego web em texto claro (normalmente redirecciona para HTTPS)."),
        PortInfo(110, "TCP", "POP3", "Email", "Recepção de email sem TLS. Prefira 995."),
        PortInfo(143, "TCP", "IMAP", "Email", "Acesso a caixas de correio sem TLS implícito. Prefira 993."),
        PortInfo(443, "TCP", "HTTPS", "Web Segura", "HTTP encriptado sobre TLS 1.2/1.3."),
        PortInfo(465, "TCP", "SMTPS", "Email Seguro", "Submissão SMTP com TLS implícito."),
        PortInfo(587, "TCP", "Submission", "Email Seguro", "Submissão SMTP autenticada (STARTTLS)."),
        PortInfo(993, "TCP", "IMAPS", "Email Seguro", "IMAP sobre TLS implícito."),
        PortInfo(995, "TCP", "POP3S", "Email Seguro", "POP3 sobre TLS implícito."),
        PortInfo(1883, "TCP", "MQTT", "IoT", "Mensageria leve para sensores/IoT sem encriptação."),
        PortInfo(8883, "TCP", "MQTT TLS", "IoT Seguro", "Mensageria MQTT protegida por TLS."),
    )

    val udpPorts: List<PortInfo> = listOf(
        PortInfo(53, "UDP", "DNS", "Resolução", "Consultas DNS clássicas por datagramas UDP."),
        PortInfo(67, "UDP", "DHCP Server", "Rede Local", "Atribuição automática de IPv4 (apenas LAN).", defaultSafeTestable = false),
        PortInfo(68, "UDP", "DHCP Client", "Rede Local", "Porta do cliente DHCP (apenas LAN).", defaultSafeTestable = false),
        PortInfo(123, "UDP", "NTP", "Sincronização", "Protocolo de sincronização horária SNTP/NTP."),
        PortInfo(443, "UDP", "QUIC / HTTP/3", "Web Moderna", "Transporte encriptado baseado em UDP para HTTP/3."),
        PortInfo(500, "UDP", "IKE", "VPN / IPsec", "Estabelecimento de chaves ISAKMP/IKEv2 para IPsec."),
        PortInfo(4500, "UDP", "IPsec NAT-T", "VPN / IPsec", "Encapsulamento IPsec através de NAT."),
        PortInfo(1194, "UDP", "OpenVPN", "VPN", "Porta tradicional OpenVPN quando configurada no servidor."),
        PortInfo(51820, "UDP", "WireGuard", "VPN", "Porta habitual WireGuard quando configurada no servidor."),
    )

    val allPorts: List<PortInfo> = tcpPorts + udpPorts

    fun hintForPort(port: Int, protocol: String): String {
        val found = allPorts.firstOrNull { it.port == port && it.protocol.equals(protocol, ignoreCase = true) }
        return found?.service ?: "Serviço personalizado"
    }
}
