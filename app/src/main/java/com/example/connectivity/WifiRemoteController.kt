package com.example.connectivity

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import com.example.ir.RemoteKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.URL

enum class WifiTvProtocol(val displayName: String, val defaultPort: Int) {
  ROKU_ECP("Roku ECP", 8060),
  TASMOTA_IOT("Tasmota / HTTP", 80),
  ANDROID_TV("Android TV LAN", 6466),
  SAMSUNG_LAN("Samsung Smart TV", 8001),
  CUSTOM_HTTP("Generic HTTP", 8080),
}

data class WifiSmartDevice(
  val id: String,
  val name: String,
  val host: String,
  val port: Int,
  val protocol: WifiTvProtocol,
  val discoverySource: String,
)

data class WifiNetworkStatus(
  val isWifiConnected: Boolean,
  val hasInternetCapability: Boolean,
  val summary: String,
)

/**
 * Real LAN Wi-Fi Smart TV discovery (SSDP UPnP + Android NsdManager mDNS) and TCP/HTTP command
 * dispatcher using ACCESS_NETWORK_STATE, ACCESS_WIFI_STATE, and INTERNET permissions.
 */
class WifiRemoteController(context: Context) {

  private val appContext = context.applicationContext
  private val connectivityManager =
    appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
  private val nsdManager =
    appContext.getSystemService(Context.NSD_SERVICE) as? NsdManager

  sealed interface SendResult {
    data class Sent(val detail: String) : SendResult
    data class Failed(val reason: String) : SendResult
  }

  fun inspectWifiStatus(): WifiNetworkStatus {
    val cm = connectivityManager ?: return WifiNetworkStatus(
      isWifiConnected = false,
      hasInternetCapability = false,
      summary = "Connectivity service unavailable",
    )
    val network = cm.activeNetwork
    val caps = if (network != null) cm.getNetworkCapabilities(network) else null
    val isWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
    val hasInternet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true

    val summary =
      when {
        isWifi -> "Connected to local Wi-Fi network"
        caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true ->
          "On mobile data — connect to Wi-Fi to control local Smart TVs"
        caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true ->
          "Connected via Ethernet LAN"
        else -> "No active Wi-Fi network"
      }

    return WifiNetworkStatus(
      isWifiConnected = isWifi || caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true,
      hasInternetCapability = hasInternet,
      summary = summary,
    )
  }

  /**
   * Discovers real Smart TVs on the local network using SSDP M-SEARCH UDP broadcast
   * combined with Android NsdManager (mDNS) for Android TV / Google Cast / AirPlay services.
   */
  suspend fun discoverLanDevices(timeoutMs: Long = 2800L): List<WifiSmartDevice> =
    withContext(Dispatchers.IO) {
      val found = LinkedHashMap<String, WifiSmartDevice>()

      // 1. Android NSD (mDNS) service discovery for Smart TVs on LAN
      val activeListeners = mutableListOf<NsdManager.DiscoveryListener>()
      val serviceTypes = listOf("_androidtvremote2._tcp.", "_googlecast._tcp.", "_airplay._tcp.")
      val nsd = nsdManager

      if (nsd != null) {
        serviceTypes.forEach { serviceType ->
          val listener =
            object : NsdManager.DiscoveryListener {
              override fun onDiscoveryStarted(regType: String) = Unit
              override fun onDiscoveryStopped(serviceType: String) = Unit
              override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
              override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
              override fun onServiceLost(service: NsdServiceInfo) = Unit

              override fun onServiceFound(service: NsdServiceInfo) {
                resolveNsdService(nsd, service) { resolved ->
                  val hostAddr = resolved.host?.hostAddress ?: return@resolveNsdService
                  val port = if (resolved.port > 0) resolved.port else 6466
                  val proto =
                    when {
                      serviceType.contains("androidtv") -> WifiTvProtocol.ANDROID_TV
                      else -> WifiTvProtocol.CUSTOM_HTTP
                    }
                  val key = "$hostAddr:$port"
                  synchronized(found) {
                    found[key] = WifiSmartDevice(
                      id = "wifi_$key",
                      name = resolved.serviceName.ifBlank { "Smart TV ($hostAddr)" },
                      host = hostAddr,
                      port = port,
                      protocol = proto,
                      discoverySource = "mDNS",
                    )
                  }
                }
              }
            }

          runCatching {
            nsd.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, listener)
            activeListeners.add(listener)
          }
        }
      }

      // 2. SSDP UPnP M-SEARCH UDP multicast (discovers Roku, Samsung, LG, Sony, DLNA TVs)
      runCatching {
        DatagramSocket().use { socket ->
          socket.soTimeout = 450
          val group = InetAddress.getByName("239.255.255.250")
          val queries = listOf(
            "M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nMAN: \"ssdp:discover\"\r\nMX: 2\r\nST: roku:ecp\r\n\r\n",
            "M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nMAN: \"ssdp:discover\"\r\nMX: 2\r\nST: urn:dial-multiscreen-org:service:dial:1\r\n\r\n",
          )
          queries.forEach { msg ->
            val bytes = msg.toByteArray()
            socket.send(DatagramPacket(bytes, bytes.size, group, 1900))
          }

          val deadline = System.currentTimeMillis() + timeoutMs
          val buf = ByteArray(2048)
          while (System.currentTimeMillis() < deadline) {
            try {
              val packet = DatagramPacket(buf, buf.size)
              socket.receive(packet)
              val payload = String(packet.data, 0, packet.length)
              val hostAddr = packet.address.hostAddress ?: continue
              val parsed = parseSsdpResponse(hostAddr, payload)
              if (parsed != null) {
                synchronized(found) {
                  found[parsed.host + ":" + parsed.port] = parsed
                }
              }
            } catch (_: SocketTimeoutException) {
              // Continue until deadline
            }
          }
        }
      }

      // Allow mDNS callbacks a brief moment if SSDP exited early
      if (activeListeners.isNotEmpty()) {
        delay(250L)
        activeListeners.forEach { listener ->
          runCatching { nsd?.stopServiceDiscovery(listener) }
        }
      }

      synchronized(found) { found.values.toList() }
    }

  @Suppress("DEPRECATION")
  private fun resolveNsdService(
    nsd: NsdManager,
    service: NsdServiceInfo,
    onResolved: (NsdServiceInfo) -> Unit,
  ) {
    runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        nsd.registerServiceInfoCallback(
          service,
          { runnable -> runnable.run() },
          object : NsdManager.ServiceInfoCallback {
            override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) = Unit
            override fun onServiceLost() = Unit
            override fun onServiceInfoCallbackUnregistered() = Unit
            override fun onServiceUpdated(serviceInfo: NsdServiceInfo) {
              onResolved(serviceInfo)
              runCatching { nsd.unregisterServiceInfoCallback(this) }
            }
          },
        )
      } else {
        nsd.resolveService(
          service,
          object : NsdManager.ResolveListener {
            override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
            override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
              onResolved(serviceInfo)
            }
          },
        )
      }
    }
  }

  private fun parseSsdpResponse(host: String, raw: String): WifiSmartDevice? {
    val lines = raw.lines()
    val serverHeader =
      lines.firstOrNull { it.startsWith("SERVER:", ignoreCase = true) }
        ?.substringAfter(":")?.trim().orEmpty()
    val stHeader =
      lines.firstOrNull { it.startsWith("ST:", ignoreCase = true) }
        ?.substringAfter(":")?.trim().orEmpty()
    val location =
      lines.firstOrNull { it.startsWith("LOCATION:", ignoreCase = true) }
        ?.substringAfter(":")?.trim().orEmpty()

    val portMatch = Regex("http://[^:/]+:(\\d+)").find(location)
    val parsedPort = portMatch?.groupValues?.getOrNull(1)?.toIntOrNull()

    return when {
      stHeader.contains("roku", ignoreCase = true) || serverHeader.contains("Roku", ignoreCase = true) ->
        WifiSmartDevice(
          id = "wifi_$host:8060",
          name = "Roku Smart TV ($host)",
          host = host,
          port = parsedPort ?: 8060,
          protocol = WifiTvProtocol.ROKU_ECP,
          discoverySource = "SSDP",
        )
      serverHeader.contains("Samsung", ignoreCase = true) ->
        WifiSmartDevice(
          id = "wifi_$host:8001",
          name = "Samsung Smart TV ($host)",
          host = host,
          port = 8001,
          protocol = WifiTvProtocol.SAMSUNG_LAN,
          discoverySource = "SSDP",
        )
      location.isNotEmpty() ->
        WifiSmartDevice(
          id = "wifi_$host:${parsedPort ?: 8080}",
          name = serverHeader.ifBlank { "Smart TV ($host)" }.take(32),
          host = host,
          port = parsedPort ?: 8080,
          protocol = WifiTvProtocol.CUSTOM_HTTP,
          discoverySource = "SSDP",
        )
      else -> null
    }
  }

  /**
   * Sends a direct HTTP GET or POST command via HttpURLConnection to a local Wi-Fi device
   * (e.g. deviceIp = "192.168.1.105", endpoint = "/cm?cmnd=Power%20TOGGLE").
   */
  suspend fun sendHttpCommand(
    deviceIp: String,
    port: Int = 80,
    endpoint: String,
    method: String = "POST",
  ): SendResult =
    withContext(Dispatchers.IO) {
      val cleanHost =
        deviceIp.trim()
          .removePrefix("http://")
          .removePrefix("https://")
          .substringBefore("/")
          .trim()

      if (cleanHost.isEmpty() || cleanHost.any { it.isWhitespace() }) {
        return@withContext SendResult.Failed("Enter a valid device IP address (e.g. 192.168.1.105).")
      }

      val normalizedEndpoint =
        endpoint.trim().let { ep ->
          when {
            ep.isEmpty() -> "/"
            ep.startsWith("/") -> ep
            else -> "/$ep"
          }
        }

      val hostWithPort =
        if (cleanHost.contains(":") || port == 80) cleanHost else "$cleanHost:$port"
      val httpMethod = if (method.equals("GET", ignoreCase = true)) "GET" else "POST"

      var connection: HttpURLConnection? = null
      try {
        val url = URL("http://$hostWithPort$normalizedEndpoint")
        connection = (url.openConnection() as HttpURLConnection).apply {
          requestMethod = httpMethod
          connectTimeout = 3000
          readTimeout = 3000
          instanceFollowRedirects = false
          if (httpMethod == "POST") {
            doOutput = false
            setFixedLengthStreamingMode(0)
          }
        }
        val responseCode = connection.responseCode
        if (responseCode in 200..299) {
          SendResult.Sent("HTTP $responseCode · $httpMethod http://$hostWithPort$normalizedEndpoint")
        } else {
          SendResult.Failed("Device replied HTTP $responseCode for $httpMethod $normalizedEndpoint")
        }
      } catch (e: Exception) {
        SendResult.Failed("HTTP $httpMethod failed for $hostWithPort (${e.message ?: "unreachable"})")
      } finally {
        connection?.disconnect()
      }
    }

  /**
   * Sends a real remote key command over local Wi-Fi HTTP using HttpURLConnection.
   */
  suspend fun sendCommand(device: WifiSmartDevice, key: RemoteKey): SendResult {
    val status = inspectWifiStatus()
    if (!status.isWifiConnected) {
      return SendResult.Failed("Connect to local Wi-Fi before sending network commands.")
    }

    val (endpoint, method) =
      when (device.protocol) {
        WifiTvProtocol.ROKU_ECP -> "/keypress/${mapKeyToRokuEcp(key)}" to "POST"
        WifiTvProtocol.TASMOTA_IOT -> mapKeyToTasmotaEndpoint(key) to "GET"
        WifiTvProtocol.SAMSUNG_LAN -> "/api/v2/?key=${key.name}" to "GET"
        WifiTvProtocol.ANDROID_TV,
        WifiTvProtocol.CUSTOM_HTTP,
        -> "/remote/key?cmd=${key.name}" to "POST"
      }

    return sendHttpCommand(
      deviceIp = device.host,
      port = device.port,
      endpoint = endpoint,
      method = method,
    )
  }

  private fun mapKeyToTasmotaEndpoint(key: RemoteKey): String =
    when (key) {
      RemoteKey.POWER -> "/cm?cmnd=Power%20TOGGLE"
      RemoteKey.VOL_UP, RemoteKey.AC_TEMP_UP -> "/cm?cmnd=Dimmer%20%2B"
      RemoteKey.VOL_DOWN, RemoteKey.AC_TEMP_DOWN -> "/cm?cmnd=Dimmer%20-"
      RemoteKey.MUTE -> "/cm?cmnd=Power%20OFF"
      RemoteKey.OK -> "/cm?cmnd=Power%20ON"
      else -> "/cm?cmnd=Event%20${key.name}"
    }

  private fun mapKeyToRokuEcp(key: RemoteKey): String =
    when (key) {
      RemoteKey.POWER -> "Power"
      RemoteKey.INPUT -> "InputTuner"
      RemoteKey.MUTE -> "VolumeMute"
      RemoteKey.VOL_UP -> "VolumeUp"
      RemoteKey.VOL_DOWN -> "VolumeDown"
      RemoteKey.CH_UP -> "ChannelUp"
      RemoteKey.CH_DOWN -> "ChannelDown"
      RemoteKey.UP -> "Up"
      RemoteKey.DOWN -> "Down"
      RemoteKey.LEFT -> "Left"
      RemoteKey.RIGHT -> "Right"
      RemoteKey.OK -> "Select"
      RemoteKey.HOME -> "Home"
      RemoteKey.BACK -> "Back"
      RemoteKey.MENU, RemoteKey.INFO -> "Info"
      RemoteKey.PLAY_PAUSE -> "Play"
      RemoteKey.REWIND -> "Rev"
      RemoteKey.FAST_FORWARD -> "Fwd"
      RemoteKey.STOP -> "Play"
      else -> key.shortLabel
    }
}
