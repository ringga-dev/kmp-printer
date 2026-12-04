package ngga.ring.printer.manager

import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import ngga.ring.printer.model.DiscoveredPrinter
import ngga.ring.printer.model.PrinterConnectionType
import platform.Foundation.NSNetService
import platform.Foundation.NSNetServiceBrowser
import platform.Foundation.NSNetServiceBrowserDelegateProtocol
import platform.Foundation.NSNetServiceDelegateProtocol
import platform.Foundation.NSNumber
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/**
 * Discovers LAN printers on iOS via Bonjour (`NSNetServiceBrowser`) for raw
 * TCP printing services (`_pdl-datastream._tcp.`, `_printer._tcp.`, `_ipp._tcp.`).
 */
internal object IosNetworkDiscovery {

    private val SERVICE_TYPES = listOf(
        "_pdl-datastream._tcp.",
        "_printer._tcp.",
        "_ipp._tcp."
    )

    fun discover(onLog: (String) -> Unit): Flow<List<DiscoveredPrinter>> = callbackFlow {
        val discovered = mutableListOf<DiscoveredPrinter>()
        val activeServices = mutableListOf<NSNetService>()
        val browsers = mutableListOf<NSNetServiceBrowser>()

        val serviceDelegate = object : NSObject(), NSNetServiceDelegateProtocol {
            override fun netServiceDidResolveAddress(sender: NSNetService) {
                val host = sender.hostName?.trimEnd('.') ?: return
                val port = sender.port.toInt().takeIf { it > 0 } ?: DEFAULT_RAW_PORT
                val entry = DiscoveredPrinter(
                    name = sender.name,
                    connectionType = PrinterConnectionType.NETWORK,
                    address = host,
                    port = port
                )
                if (discovered.none { it.address == entry.address && it.port == entry.port }) {
                    discovered.add(entry)
                    trySend(discovered.toList())
                }
            }

            override fun netService(sender: NSNetService, didNotResolve: Map<Any?, *>) {
                onLog("Bonjour resolve failed for ${sender.name}")
            }
        }

        val browserDelegate = object : NSObject(), NSNetServiceBrowserDelegateProtocol {
            override fun netServiceBrowser(
                browser: NSNetServiceBrowser,
                didFindService: NSNetService,
                moreComing: Boolean
            ) {
                activeServices.add(didFindService)
                didFindService.delegate = serviceDelegate
                didFindService.resolveWithTimeout(RESOLVE_TIMEOUT_SECONDS)
            }

            override fun netServiceBrowser(
                browser: NSNetServiceBrowser,
                didNotSearch: Map<Any?, *>
            ) {
                val errorCode = (didNotSearch["NSNetServicesErrorCode"] as? NSNumber)?.intValue
                onLog("Bonjour search error (code=${errorCode ?: "unknown"})")
            }
        }

        dispatch_async(dispatch_get_main_queue()) {
            onLog("Starting iOS Bonjour printer discovery...")
            SERVICE_TYPES.forEach { serviceType ->
                val browser = NSNetServiceBrowser().apply {
                    delegate = browserDelegate
                    searchForServicesOfType(serviceType, inDomain = "local.")
                }
                browsers.add(browser)
            }
        }

        awaitClose {
            dispatch_async(dispatch_get_main_queue()) {
                browsers.forEach { it.stop() }
                activeServices.forEach { it.stop() }
                browsers.clear()
                activeServices.clear()
            }
        }
    }

    private const val DEFAULT_RAW_PORT = 9100
    private const val RESOLVE_TIMEOUT_SECONDS = 3.0
}
