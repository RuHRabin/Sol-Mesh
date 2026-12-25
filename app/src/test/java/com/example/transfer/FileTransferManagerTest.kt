package com.example.transfer

import androidx.room.Room
import com.example.data.AppDatabase
import com.example.data.TransferEntity
import com.example.protocol.FileCommandType
import com.example.protocol.FileEnvelope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random

/** Two phones, joined by a link that a test can cut. */
@RunWith(RobolectricTestRunner::class)
class FileTransferManagerTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var alice: Phone
    private lateinit var bob: Phone

    /** The link goes down after this many more chunks. */
    private val chunksUntilCut = AtomicInteger(Int.MAX_VALUE)

    private inner class Phone(val name: String, val other: () -> Phone) : FileLink {
        val database = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java).build()
        val transfers = FileTransferManager(RuntimeEnvironment.getApplication(), scope, database, this)

        override fun isConnected(peerId: String) = chunksUntilCut.get() > 0

        override fun sendFileEnvelope(recipientPeerId: String, envelope: FileEnvelope): Boolean {
            if (!isConnected(recipientPeerId)) return false
            if (envelope.command == FileCommandType.FILE_CHUNK) chunksUntilCut.decrementAndGet()
            other().transfers.handleIncomingFileEnvelope(envelope.copy(senderPeerId = name, recipientPeerId = recipientPeerId))
            return true
        }

        suspend fun transfer(): TransferEntity? = database.transferDao().getAllTransfersFlow().first().firstOrNull()

        /** Waits for a status, then checks that it stays. */
        suspend fun expect(status: String): TransferEntity {
            repeat(200) {
                if (transfer()?.status == status) {
                    delay(500)
                    assertEquals("$name's transfer", status, transfer()?.status)
                    return transfer()!!
                }
                delay(50)
            }
            assertEquals("$name's transfer", status, transfer()?.status)
            return transfer()!!
        }
    }

    @Before
    fun setup() {
        alice = Phone("alice") { bob }
        bob = Phone("bob") { alice }
    }

    @After
    fun tearDown() {
        scope.cancel()
        alice.database.close()
        bob.database.close()
    }

    private fun file(size: Int): File =
        folder.newFile("notes.bin").apply { writeBytes(Random(1).nextBytes(size)) }

    @Test
    fun fileArrivesCompleteAndStaysCompleteOnBothSides() = runBlocking {
        val sent = file(20 * FileTransferManager.CHUNK_SIZE + 5)
        alice.transfers.sendFile("bob", sent)
        val received = bob.expect("COMPLETED")
        assertArrayEquals(sent.readBytes(), File(received.localFilePath).readBytes())
        assertEquals(21, alice.expect("COMPLETED").chunksTransferred)
    }

    @Test
    fun emptyFileArrives() = runBlocking {
        alice.transfers.sendFile("bob", file(0))
        assertEquals(0L, File(bob.expect("COMPLETED").localFilePath).length())
        alice.expect("COMPLETED")
        Unit
    }

    @Test
    fun senderCanResumeAfterTheConnectionDropped() = runBlocking {
        val sent = file(6 * FileTransferManager.CHUNK_SIZE)
        chunksUntilCut.set(3)
        alice.transfers.sendFile("bob", sent)
        val paused = alice.expect("PAUSED")
        chunksUntilCut.set(Int.MAX_VALUE)
        alice.transfers.resumeTransfer(paused.fileId)
        val received = bob.expect("COMPLETED")
        assertArrayEquals(sent.readBytes(), File(received.localFilePath).readBytes())
        alice.expect("COMPLETED")
        Unit
    }
}
