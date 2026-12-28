package com.achak.vpn.files

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.api.Test
import java.io.File

class FileManagerTest {

    @TempDir
    lateinit var tmp: File

    private fun fm() = FileManager(File(tmp, "root"))

    @Test
    fun createReadWriteSurvivesNewInstance() {
        val m = fm()
        m.createFile("configs/server.conf", "host=a")
        m.write("configs/server.conf", "host=b")
        // Simulate app restart: new instance over same directory.
        val again = FileManager(File(tmp, "root"))
        assertEquals("host=b", again.read("configs/server.conf"))
    }

    @Test
    fun createFileFailsIfExists() {
        val m = fm()
        m.createFile("a.txt")
        assertThrows(java.io.IOException::class.java) { m.createFile("a.txt") }
    }

    @Test
    fun blocksPathTraversal() {
        val m = fm()
        assertThrows(SecurityException::class.java) { m.resolve("../outside.txt") }
        assertThrows(SecurityException::class.java) { m.createFile("../../evil.txt") }
    }

    @Test
    fun renameCopyMoveDelete() {
        val m = fm()
        m.createFile("dir/x.json", "{}")
        m.rename("dir/x.json", "y.json")
        assertFalse(m.resolve("dir/x.json").exists())
        assertTrue(m.resolve("dir/y.json").exists())
        m.copy("dir/y.json", "copy/y.json")
        assertEquals("{}", m.read("copy/y.json"))
        m.move("copy/y.json", "moved/y.json")
        assertFalse(m.resolve("copy/y.json").exists())
        assertTrue(m.delete("moved"))
        assertFalse(m.resolve("moved").exists())
    }

    @Test
    fun renameRejectsSeparators() {
        val m = fm()
        m.createFile("a.txt")
        assertThrows(IllegalArgumentException::class.java) { m.rename("a.txt", "../b.txt") }
    }

    @Test
    fun searchIsCaseInsensitive() {
        val m = fm()
        m.createFile("Notes/ReadMe.TXT")
        val hits = m.search("readme")
        assertEquals(1, hits.size)
    }

    @Test
    fun backupAndRestoreRoundTrip() {
        val m = fm()
        m.createFile("profiles/a.json", "{\"n\":1}")
        val zip = File(tmp, "backup.zip")
        m.backup(zip)
        m.delete("profiles")
        m.restore(zip)
        assertEquals("{\"n\":1}", m.read("profiles/a.json"))
    }
}
