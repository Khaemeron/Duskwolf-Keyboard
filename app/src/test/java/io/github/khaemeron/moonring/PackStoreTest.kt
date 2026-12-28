// SPDX-License-Identifier: GPL-3.0-only
package io.github.khaemeron.moonring

import java.io.File
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PackStoreTest {
    @get:Rule val temp = TemporaryFolder()

    private val assets = File("src/main/assets")
    private val packs = Pack.parseAll(File(assets, "packs/manifest.json").readText())

    private class Memory : LockState {
        override var activePack: String? = null
        override fun swear(id: String): Boolean { activePack = id; return true }
        override fun clear(): Boolean { activePack = null; return true }
    }

    private val lock = Memory()
    private fun store(root: File, broken: String? = null) = PackStore(root, { path ->
        if (path == broken) "damaged".byteInputStream() else File(assets, path).inputStream()
    }, lock)

    @Test fun fourPacksAreListed() {
        assertEquals(listOf("fenrir", "delta", "alpha", "lycan"), packs.map { it.id })
    }

    @Test fun onlyTheSwornPackIsUnpackedAndTheLexiconStays() {
        val root = temp.newFolder()
        val words = File(root, "lexicon/words.txt").apply { parentFile!!.mkdirs(); writeText("kept") }
        val store = store(root)
        store.install(packs[0])
        store.install(packs[3])
        assertEquals(listOf("lycan"), File(root, "packs").list()!!.toList())
        assertEquals("lycan", store.active(packs)!!.id)
        store.reset()
        assertNull(lock.activePack)
        assertEquals("kept", words.readText())
    }

    @Test fun aDamagedFileSwearsNothing() {
        val store = store(temp.newFolder(), "packs/delta/audio/howl.ogg")
        assertThrows(IOException::class.java) { store.install(packs[1]) }
        assertNull(lock.activePack)
        assertFalse(store.folder("delta").exists())
    }

    @Test fun aMissingFileSendsYouBackToTheThroneRoom() {
        val store = store(temp.newFolder())
        store.install(packs[2])
        assertTrue(File(store.folder("alpha"), "audio/howl.ogg").delete())
        assertNull(store.active(packs))
        assertNull(lock.activePack)
    }
}
