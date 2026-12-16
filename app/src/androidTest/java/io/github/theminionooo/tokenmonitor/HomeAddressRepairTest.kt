package io.github.theminionooo.tokenmonitor

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.platform.app.InstrumentationRegistry
import io.github.theminionooo.tokenmonitor.data.HubRepository
import io.github.theminionooo.tokenmonitor.data.network.WireHubSnapshot
import io.github.theminionooo.tokenmonitor.data.network.HubNetworkTrust
import io.github.theminionooo.tokenmonitor.data.storage.SecureConnectionStore
import io.github.theminionooo.tokenmonitor.data.storage.WidgetRefreshInterval
import io.github.theminionooo.tokenmonitor.data.storage.WidgetRefreshPreferences
import io.github.theminionooo.tokenmonitor.data.storage.WidgetRefreshSettings
import io.github.theminionooo.tokenmonitor.domain.HubConnection
import java.io.File
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.util.Collections
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.*
import org.junit.Test

class HomeAddressRepairTest {
    @Test fun repairChecksTheChosenAddressAndPreservesPairingOnFailure() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val target = instrumentation.targetContext
        check(target.packageName.endsWith(".preview"))
        grantFixtureNetworkAccess()
        HubNetworkTrust.forgetApproval()
        val context = object : ContextWrapper(target) {
            override fun getApplicationContext(): Context = this
            override fun getFilesDir(): File = File(target.cacheDir, "repair-test").apply { mkdirs() }
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
                target.getSharedPreferences("repair-test-$name", mode)
        }
        val store = SecureConnectionStore(context)
        val address = NetworkInterface.getNetworkInterfaces().toList().flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>().first { it.isSiteLocalAddress }.hostAddress
        val saved = HubConnection("http://100.100.100.100:17321", "synthetic-repair-secret", false, "http://192.168.1.2:17321")
        store.save(saved)
        val requests = Collections.synchronizedList(mutableListOf<Pair<String, String?>>())
        ServerSocket(0).use { server ->
            server.soTimeout = 10_000
            val reject = AtomicBoolean(false)
            val revokeAfterHealth = AtomicBoolean(false)
            val peer = thread(isDaemon = true) {
                while (!server.isClosed) {
                    runCatching {
                        server.accept().use { socket ->
                            val reader = socket.getInputStream().bufferedReader()
                            val path = reader.readLine().split(' ')[1]
                            var auth: String? = null
                            while (true) {
                                val line = reader.readLine() ?: break
                                if (line.isEmpty()) break
                                if (line.startsWith("Authorization:", true)) auth = line.substringAfter(':').trim()
                            }
                            requests.add(path to auth)
                            val status = if (reject.get() && path != "/api/health") 401 else 200
                            val body = when (path) {
                                "/api/health" -> """{"ok":true,"role":"hub"}"""
                                "/api/stats" -> """{"periods":{"today":{"totalTokens":1234}}}"""
                                else -> "{}"
                            }
                            if (path == "/api/health" && revokeAfterHealth.compareAndSet(true, false)) HubNetworkTrust.forgetApproval()
                            socket.getOutputStream().write("HTTP/1.1 $status OK\r\nContent-Length: ${body.toByteArray().size}\r\nConnection: close\r\n\r\n$body".toByteArray())
                        }
                    }
                }
            }
            val cacheEntered = CountDownLatch(1)
            val releaseCache = CountDownLatch(1)
            val repository = withContext(Dispatchers.Main) { HubRepository(context) {
                cacheEntered.countDown()
                check(releaseCache.await(10, TimeUnit.SECONDS))
                WireHubSnapshot("""{"ok":true,"role":"hub"}""", """{"periods":{"today":{"totalTokens":1}}}""", null, null, null, 1)
            } }
            try {
                assertTrue(cacheEntered.await(5, TimeUnit.SECONDS))
                val newAddress = "http://$address:${server.localPort}"
                assertNotNull(withContext(Dispatchers.Main) { repository.repairHomeAddress(newAddress) })
                assertTrue(requests.isEmpty())
                assertEquals(saved, store.read())
                withContext(Dispatchers.Main) { assertTrue(repository.trustCurrentHomeNetwork(requireNotNull(HubNetworkTrust.read(target).lanCandidate))) }
                revokeAfterHealth.set(true)
                assertNotNull(withContext(Dispatchers.Main) { repository.repairHomeAddress(newAddress) })
                assertEquals(listOf("/api/health" to null), requests.toList())
                requests.clear()
                withContext(Dispatchers.Main) { assertTrue(repository.trustCurrentHomeNetwork(requireNotNull(HubNetworkTrust.read(target).lanCandidate))) }
                assertNull(withContext(Dispatchers.Main) { repository.repairHomeAddress(newAddress) })
                releaseCache.countDown()
                repository.cacheLoadJob?.join()
                assertEquals("Late cache must not replace a verified Hub response", 1234L, repository.state.value.snapshot?.today?.totalTokens)
                val repaired = store.read()!!
                assertEquals(saved.baseUrl, repaired.baseUrl)
                assertEquals(saved.secret, repaired.secret)
                assertEquals(newAddress, repaired.fallbackUrl)
                assertEquals(newAddress, repository.state.value.activeUrl)
                assertNull(requests.first().second)
                assertTrue(requests.drop(1).all { it.second == "Bearer ${saved.secret}" })
                reject.set(true)
                assertNotNull(withContext(Dispatchers.Main) { repository.repairHomeAddress(newAddress) })
                assertEquals(repaired, store.read())
                val refresh = WidgetRefreshSettings(WidgetRefreshInterval.Thirty, wifiOnly = false)
                WidgetRefreshPreferences(context).save(refresh)
                val secret = "fixture-rotated-secret"
                assertNotNull(withContext(Dispatchers.Main) {
                    repository.validateAndSave(repaired.baseUrl, newAddress, secret, allowLocalNetwork = false)
                })
                assertEquals(refresh, WidgetRefreshPreferences(context).settings)
                assertEquals(repaired, store.read())
                reject.set(false)
                assertNull(withContext(Dispatchers.Main) {
                    repository.validateAndSave(repaired.baseUrl, newAddress, secret, allowLocalNetwork = false)
                })
                assertEquals(secret, store.read()?.secret)
                assertEquals(refresh, WidgetRefreshPreferences(context).settings)
            } finally {
                releaseCache.countDown()
                withContext(Dispatchers.Main) { repository.close() }
                server.close()
                peer.join(1000)
                store.clear()
                HubNetworkTrust.forgetApproval()
            }
        }
    }
}
