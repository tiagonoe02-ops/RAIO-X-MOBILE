# RAIO-X — Mobile Network Diagnostics & Analysis

Plataforma profissional nativa para **diagnóstico, análise de protocolos e auditoria defensiva de redes móveis Android**, desenvolvida em **Kotlin**, **Jetpack Compose**, **Material Design 3**, **Room**, **DataStore**, **WorkManager**, **OkHttp**, **Kotlinx Serialization** e **ZXing**.

---

## Arquitectura

```
app/src/main/java/com/example/
├── RaioXApplication.kt          # Inicialização do AppContainer e canais de notificação
├── MainActivity.kt              # Edge-to-edge host e injeção dos ViewModels
├── di/AppContainer.kt           # Grafo de dependências por constructor injection
├── domain/model/                # Modelos de diagnóstico, relatórios e VPN
├── data/
│   ├── local/                   # Room Database (5 entidades + DAOs reactivos) & DataStore
│   ├── security/                # Android Keystore AES-256-GCM, TargetValidator, VpnConfigParser
│   ├── catalog/                 # Portas TCP/UDP, 14 Protocolos e Operadoras MZ
│   └── repository/              # Repositories (History, VPN, Carrier, Monitoring, Reports)
├── diagnostics/                 # Motores reais de rede (TCP, UDP, Payload, DNS/DoH, TLS, MTU, Speed)
├── vpn/                         # EndpointProbe & Android VpnService honest lifecycle wrapper
├── monitoring/                  # NetworkMonitorWorker & MonitorScheduler (WorkManager)
├── reports/                     # ReportExporter (PDF, JSON, CSV via FileProvider)
└── ui/
    ├── theme/                   # Paleta RAIO-X (#05080A / #00FF9C / #00E5FF) + Fontes locais
    ├── components/              # Radar animado, grelha, gráficos Canvas, Terminal, Hex Dump
    ├── navigation/              # Navegação type-safe adaptativa (NavigationBar / NavigationRail)
    ├── viewmodel/               # StateFlow ViewModels
    └── screens/                 # 12 ecrãs funcionais
```

> **Nota técnica sobre DI:** O projecto utiliza `AppContainer` com *constructor injection* puro em vez de Hilt, assegurando compatibilidade imediata com Kotlin 2.4 / AGP 9.1 e testes Robolectric rápidos sem riscos de incompatibilidade de metadados KSP/Hilt.

---

## Módulos Implementados e Limitações Transparentes

1. **Dashboard Principal:** Estado real via `ConnectivityManager`, `LinkProperties` e `TelephonyManager`; IP local, IP público (apenas com consentimento explícito), DNS activo, DNS Privado (DoT), latência, jitter, perda, download/upload conservadores, radar animado, terminal de eventos e botão **INICIAR RADIOGRAFIA**.
2. **FEIXE (TCP & UDP):**
   - **TCP Connect:** resolução DNS prévia, RTT, timeout configurável e classificação precisa (`Acessível`, `Recusada`, `Timeout`, `Erro DNS`, `Inconclusivo`). Um timeout nunca é classificado como porta fechada.
   - **UDP Controlado:** consultas reais DNS wire (RFC 1035) e SNTP (RFC 4330), com comparação TCP e tratamento honesto de ausência de resposta como **inconclusivo**.
3. **FEIXE.PAYLOAD:** 6 padrões de payload (`0x00`, `0xFF`, `UTF-8`, `JSON`, `GZIP`, `SecureRandom`), hash SHA-256, taxa de compressão, visualização Hexadecimal + ASCII, leitura de cabeçalhos HTTP, comparação pequeno/grande, limite configurável e cancelamento imediato.
4. **DENSIDADE DNS:** Comparação entre DNS do Sistema Android, DNS da Rede (UDP 53), Cloudflare DoH, Quad9 DoH e Google DoH para **11 tipos de registo** (`A`, `AAAA`, `CNAME`, `MX`, `TXT`, `NS`, `SOA`, `SRV`, `CAA`, `SPF`, `DMARC`). Apresenta hipóteses técnicas em vez de acusar manipulação sem evidência.
5. **CONTRASTE TLS:** Validação estrita (nunca desactiva `X509TrustManager`), TLS 1.2/1.3, cipher suite, ALPN (`h2`/`http/1.1`), cadeia de certificados X.509, SANs, validade/expiração e indicadores de confiança.
6. **ESTRUTURA (Portas & Protocolos):** Tabela informativa TCP/UDP com teste individual autorizado e enciclopédia de 14 protocolos (HTTP/1.1, HTTP/2, HTTP/3, QUIC, TCP, UDP, DNS, DoH, DoT, TLS, MQTT, CoAP, WebSocket, ICMP).
7. **ANÁLISE DE MTU:** Leitura do MTU reportado pelo Android (`LinkProperties.getMtu()` / `NetworkInterface.getMTU()`) e sondas progressivas TCP/UDP. Limitações de ICMP DF/PMTUD sem root estão explicitamente documentadas.
8. **TÚNEL (VPN):** Importação via SAF de perfis `.ovpn` e `.conf`, armazenamento cifrado com **Android Keystore (AES-256-GCM)**, geração real de **QR Code WireGuard via ZXing** (sem expor chaves privadas automaticamente), verificação de endpoint TCP/UDP e integração com `Android VpnService`. **Transparência:** o `RaioXVpnService` nunca reporta um túnel como "activo" sem um handshake real — a encapsulação real de pacotes WireGuard/OpenVPN requer integrar os motores nativos auditados (`wireguard-android` / `ics-openvpn`).
9. **TRIPLO (Operadoras MZ):** Comparador para **Vodacom Moçambique**, **Movitel** e **Tmcel**. Só grava medições para a operadora à qual o dispositivo está efectivamente ligado.
10. **RADIOGRAFIA (Relatórios & Histórico):** Pontuação **explicável** (peso e justificação por critério), anomalias, recomendações defensivas, histórico local Room filtrável e exportação real em **PDF, JSON e CSV** via `FileProvider`.
11. **Monitorização (WorkManager):** Observa mudanças de rede, DNS e IP local em intervalos respeitadores da bateria (15–360 min).
12. **Modo DEMO Isolado:** Desactivado por defeito. Quando activado, exibe banner de aviso e nunca se mistura com medições reais.

---

## Compilação e Testes

```bash
# Testes unitários e Robolectric
./gradlew :app:testDebugUnitTest

# Compilar APK Debug
./gradlew :app:assembleDebug
```

O APK Debug é gerado em `app/build/outputs/apk/debug/`.

## Compatibilidade

- **Compatibilidade mínima do template:** `minSdk 24` (Android 7.0+), com suporte completo e verificações de API para **Android 9 (API 28)** até **Android 17 (API 37)**.
- Nenhuma chave privada, senha ou segredo é incluído no repositório.

## Uso Ético e Defensivo

O RAIO-X foi concebido exclusivamente para **diagnóstico defensivo em redes e destinos próprios ou expressamente autorizados**. Não inclui varrimento massivo de portas, evasão de firewalls, intercepção de tráfego ou testes de carga.
