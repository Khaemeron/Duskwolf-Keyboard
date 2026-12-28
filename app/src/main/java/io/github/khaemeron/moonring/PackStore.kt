// SPDX-License-Identifier: GPL-3.0-only
package io.github.khaemeron.moonring

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest

/** The oath. [swear] and [clear] return false when the value could not be saved. */
interface LockState {
    val activePack: String?
    fun swear(id: String): Boolean
    fun clear(): Boolean
}

/**
 * Unpacks the chosen pack into app storage and removes every other pack's files.
 *
 * Files inside an installed APK cannot be deleted, so "purge" applies to app storage: only the
 * sworn pack is ever unpacked. Everything here stays inside `root/packs`; the shared lexicon
 * lives beside it in `root/lexicon` and is never touched.
 */
class PackStore(
    root: File,
    private val asset: (String) -> InputStream,
    private val lock: LockState,
) {
    private val packs = File(root, "packs")
    private val staging = File(packs, ".staging")

    fun folder(id: String) = File(packs, id)

    /** The sworn pack if its files are still whole; otherwise clears up and returns null. */
    fun active(known: List<Pack>): Pack? {
        val pack = known.firstOrNull { it.id == lock.activePack }
        if (pack != null && intact(pack, folder(pack.id))) return pack
        reset()
        return null
    }

    /** Verify, stage, purge, and only then swear the oath. Throws without swearing on failure. */
    @Synchronized
    fun install(pack: Pack) {
        pack.files.forEach { file ->
            val found = try {
                asset("packs/${pack.id}/${file.path}").use(::sha256)
            } catch (e: IOException) {
                throw IOException("${file.path} is missing", e)
            }
            if (found != file.sha256) throw IOException("${file.path} is damaged")
        }
        delete(packs)
        pack.files.forEach { file ->
            val target = File(staging, file.path)
            val parent = target.parentFile!!
            if (!parent.isDirectory && !parent.mkdirs()) throw IOException("cannot create folders")
            asset("packs/${pack.id}/${file.path}").use { input ->
                target.outputStream().use { input.copyTo(it) }
            }
        }
        if (!intact(pack, staging)) throw IOException("copy did not verify")
        if (!staging.renameTo(folder(pack.id))) throw IOException("cannot move the pack into place")
        if (!lock.swear(pack.id)) throw IOException("cannot save the choice")
    }

    /** Back to the Throne Room. The oath is cleared first, so a crash here cannot strand it. */
    @Synchronized
    fun reset() {
        lock.clear()
        delete(packs)
    }

    private fun intact(pack: Pack, at: File) = pack.files.all { file ->
        val f = File(at, file.path)
        f.isFile && f.inputStream().use(::sha256) == file.sha256
    }

    private fun delete(folder: File) {
        if (folder.exists() && !folder.deleteRecursively()) throw IOException("cannot purge old packs")
    }

    private fun sha256(input: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(8192)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            digest.update(buffer, 0, n)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
