package ngga.ring.printer.manager

import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CPointerVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.pointed
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ngga.ring.printer.model.PrinterConfig
import ngga.ring.printer.util.PrinterLogger
import platform.posix.AF_INET
import platform.posix.EINPROGRESS
import platform.posix.F_GETFL
import platform.posix.F_SETFL
import platform.posix.O_NONBLOCK
import platform.posix.POLLIN
import platform.posix.POLLOUT
import platform.posix.SOCK_STREAM
import platform.posix.SOL_SOCKET
import platform.posix.SO_ERROR
import platform.posix.SO_NOSIGPIPE
import platform.posix.addrinfo
import platform.posix.close
import platform.posix.connect
import platform.posix.errno
import platform.posix.fcntl
import platform.posix.freeaddrinfo
import platform.posix.getaddrinfo
import platform.posix.getsockopt
import platform.posix.poll
import platform.posix.pollfd
import platform.posix.recv
import platform.posix.send
import platform.posix.setsockopt
import platform.posix.socklen_tVar
import platform.posix.socket

/**
 * iOS TCP network connector backed by POSIX sockets with non-blocking
 * connect timeout, `poll()`-bounded readback, hostname resolution, and
 * `SO_NOSIGPIPE` protection.
 */
@OptIn(ExperimentalForeignApi::class)
class IosNetworkConnector : BasePrinterConnector() {
    private var socketFd: Int = -1
    private var connected: Boolean = false

    override suspend fun connect(config: PrinterConfig): Boolean = withContext(Dispatchers.Default) {
        configureFlowControl(config)
        disconnect()

        val host = config.address?.trim().orEmpty()
        if (host.isEmpty() || config.port <= 0) return@withContext false

        val timeoutMs = config.connectionTimeoutMs.coerceAtLeast(MIN_TIMEOUT_MS)

        memScoped {
            val hints = alloc<addrinfo>().apply {
                ai_family = AF_INET
                ai_socktype = SOCK_STREAM
            }
            val resultPtr = alloc<CPointerVar<addrinfo>>()
            val gaiStatus = getaddrinfo(host, config.port.toString(), hints.ptr, resultPtr.ptr)
            if (gaiStatus != 0 || resultPtr.value == null) {
                PrinterLogger.warn(TAG, "DNS/address resolution failed for $host:${config.port}")
                return@withContext false
            }

            try {
                var cursor = resultPtr.value
                while (cursor != null) {
                    val info = cursor.pointed
                    val sock = socket(info.ai_family, info.ai_socktype, info.ai_protocol)
                    if (sock != -1) {
                        enableNoSigPipe(sock)
                        if (connectWithTimeout(sock, info, timeoutMs)) {
                            socketFd = sock
                            connected = true
                            return@withContext true
                        }
                        close(sock)
                    }
                    cursor = info.ai_next
                }
                false
            } finally {
                freeaddrinfo(resultPtr.value)
            }
        }
    }

    override suspend fun sendRawData(data: ByteArray): Boolean = withContext(Dispatchers.Default) {
        val sock = socketFd
        if (sock == -1 || !connected) return@withContext false
        if (data.isEmpty()) return@withContext true

        data.usePinned { pinned ->
            var sentTotal = 0
            while (sentTotal < data.size) {
                val remaining = (data.size - sentTotal).toULong()
                val written = send(sock, pinned.addressOf(sentTotal), remaining, 0)
                if (written <= 0L) {
                    connected = false
                    return@withContext false
                }
                sentTotal += written.toInt()
            }
            true
        }
    }

    override suspend fun readData(count: Int, timeout: Long): ByteArray? = withContext(Dispatchers.Default) {
        val sock = socketFd
        if (sock == -1 || !connected || count <= 0) return@withContext null

        val timeoutMs = timeout.coerceIn(1L, Int.MAX_VALUE.toLong()).toInt()
        val ready = memScoped {
            val pfd = alloc<pollfd>().apply {
                fd = sock
                events = POLLIN.toShort()
            }
            poll(pfd.ptr, 1u, timeoutMs) > 0
        }
        if (!ready) return@withContext null

        val buffer = ByteArray(count)
        buffer.usePinned { pinned ->
            val bytesRead = recv(sock, pinned.addressOf(0), count.toULong(), 0)
            when {
                bytesRead > 0L -> buffer.copyOf(bytesRead.toInt())
                bytesRead == 0L -> {
                    connected = false
                    null
                }
                else -> null
            }
        }
    }

    override suspend fun disconnect() {
        if (socketFd != -1) {
            close(socketFd)
            socketFd = -1
        }
        connected = false
    }

    override fun isConnected(): Boolean = connected && socketFd != -1

    private fun enableNoSigPipe(sock: Int) {
        memScoped {
            val opt = alloc<IntVar>().apply { value = 1 }
            setsockopt(sock, SOL_SOCKET, SO_NOSIGPIPE, opt.ptr, sizeOf<IntVar>().toUInt())
        }
    }

    private fun connectWithTimeout(sock: Int, info: addrinfo, timeoutMs: Int): Boolean {
        val addr = info.ai_addr ?: return false
        val originalFlags = fcntl(sock, F_GETFL, 0)
        if (originalFlags == -1) return false

        if (fcntl(sock, F_SETFL, originalFlags or O_NONBLOCK) == -1) {
            return false
        }

        val immediate = connect(sock, addr, info.ai_addrlen)
        val connectedOk = if (immediate == 0) {
            true
        } else if (errno == EINPROGRESS) {
            memScoped {
                val pfd = alloc<pollfd>().apply {
                    fd = sock
                    events = POLLOUT.toShort()
                }
                val polled = poll(pfd.ptr, 1u, timeoutMs)
                if (polled <= 0) {
                    false
                } else {
                    val soError = alloc<IntVar>()
                    val len = alloc<socklen_tVar>().apply { value = sizeOf<IntVar>().toUInt() }
                    getsockopt(sock, SOL_SOCKET, SO_ERROR, soError.ptr, len.ptr) == 0 && soError.value == 0
                }
            }
        } else {
            false
        }

        fcntl(sock, F_SETFL, originalFlags)
        return connectedOk
    }

    private companion object {
        const val TAG = "IosNetworkConnector"
        const val MIN_TIMEOUT_MS = 500
    }
}
