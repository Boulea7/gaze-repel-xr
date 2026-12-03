package io.github.boulea7.gazerepel.core

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * File-backed JSON store with the SPEC §7 durability contract:
 *
 *  - writes go to `&lt;name&gt;.tmp` in the same directory and are atomically
 *    renamed over the target (POSIX rename replaces the destination);
 *  - a missing file yields `null` (caller starts from defaults);
 *  - an unreadable or unparseable file is renamed to
 *    `&lt;name&gt;.corrupt-&lt;epochMs&gt;` and `null` is returned, so the app
 *    never crashes on damaged data and the bad file is preserved for inspection.
 */
class JsonFileStore<T>(
    private val file: File,
    private val encode: (T) -> String,
    private val decode: (String) -> T,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {

    /** Loads and decodes; returns null when absent or after quarantining corruption. */
    fun load(): T? {
        if (!file.exists()) return null
        val text = try {
            file.readText(Charsets.UTF_8)
        } catch (e: IOException) {
            quarantine()
            return null
        }
        return try {
            decode(text)
        } catch (e: Exception) {
            // org.json.JSONException, malformed numbers, etc. — isolate and reset.
            quarantine()
            null
        }
    }

    /** Atomically persists [value]. */
    fun save(value: T) {
        val parent = file.parentFile
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw IOException("Cannot create data directory: $parent")
        }
        val tmp = File(parent, file.name + TMP_SUFFIX)
        try {
            tmp.writeText(encode(value), Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                // Some filesystems / Android versions return false from renameTo;
                // fall back to an atomic NIO move with replacement.
                Files.move(
                    tmp.toPath(),
                    file.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            }
        } catch (e: Exception) {
            runCatching { if (tmp.exists()) tmp.delete() }
            throw IOException("Failed to persist ${file.name}", e)
        }
    }

    /** Renames the damaged file aside; best effort, never throws. */
    private fun quarantine() {
        val target = File(file.parentFile, "${file.name}.corrupt-${clock()}")
        runCatching { file.renameTo(target) }
    }

    private companion object {
        const val TMP_SUFFIX = ".tmp"
    }
}
