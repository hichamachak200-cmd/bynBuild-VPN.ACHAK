package com.achak.vpn.files

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * File manager confined to a single root directory.
 * Every path is resolved and checked against [root] to prevent traversal outside it.
 */
class FileManager(root: File) {

    val root: File = root.canonicalFile.also {
        if (!it.exists()) it.mkdirs()
        require(it.isDirectory) { "Root is not a directory: ${it.path}" }
    }

    /** Resolve a relative path inside root. Throws if it escapes root. */
    fun resolve(relative: String): File {
        require(relative.isNotBlank()) { "Path must not be blank" }
        require(!relative.contains('\u0000')) { "Path contains NUL" }
        val candidate = File(root, relative).canonicalFile
        val rootPath = root.path + File.separator
        if (candidate.path != root.path && !candidate.path.startsWith(rootPath)) {
            throw SecurityException("Path escapes root: $relative")
        }
        return candidate
    }

    fun createFile(relative: String, content: String = ""): File {
        val f = resolve(relative)
        if (f.exists()) throw IOException("Already exists: $relative")
        f.parentFile?.mkdirs()
        writeAtomic(f, content)
        return f
    }

    fun createFolder(relative: String): File {
        val f = resolve(relative)
        if (f.exists()) throw IOException("Already exists: $relative")
        if (!f.mkdirs()) throw IOException("Cannot create folder: $relative")
        return f
    }

    fun read(relative: String): String = resolve(relative).readText(Charsets.UTF_8)

    /**
     * Writes via a temporary file and an atomic rename, so a crash mid-write
     * cannot leave a half-written file behind.
     */
    fun write(relative: String, content: String) {
        writeAtomic(resolve(relative), content)
    }

    private fun writeAtomic(target: File, content: String) {
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, ".${target.name}.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        Files.move(
            tmp.toPath(), target.toPath(),
            StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE
        )
    }

    fun delete(relative: String): Boolean {
        val f = resolve(relative)
        if (f == root) throw IllegalArgumentException("Cannot delete root")
        return f.deleteRecursively()
    }

    fun rename(relative: String, newName: String): File {
        require(newName.isNotBlank() && !newName.contains('/') && !newName.contains('\\')) {
            "Invalid name: $newName"
        }
        val src = resolve(relative)
        val dst = File(src.parentFile, newName).canonicalFile
        check(dst.parentFile == src.parentFile) { "Rename must stay in same folder" }
        if (dst.exists()) throw IOException("Target exists: $newName")
        if (!src.renameTo(dst)) throw IOException("Rename failed: $relative")
        return dst
    }

    fun copy(from: String, to: String): File {
        val src = resolve(from)
        val dst = resolve(to)
        if (dst.exists()) throw IOException("Target exists: $to")
        dst.parentFile?.mkdirs()
        if (src.isDirectory) src.copyRecursively(dst, overwrite = false)
        else src.copyTo(dst, overwrite = false)
        return dst
    }

    fun move(from: String, to: String): File {
        val src = resolve(from)
        val dst = resolve(to)
        if (dst.exists()) throw IOException("Target exists: $to")
        dst.parentFile?.mkdirs()
        Files.move(src.toPath(), dst.toPath(), StandardCopyOption.ATOMIC_MOVE)
        return dst
    }

    fun list(relative: String = "."): List<File> =
        resolve(relative).listFiles()?.sortedBy { it.name.lowercase() } ?: emptyList()

    /** Case-insensitive search of file names under [relative]. */
    fun search(query: String, relative: String = "."): List<File> {
        require(query.isNotBlank()) { "Query must not be blank" }
        val q = query.lowercase()
        return resolve(relative).walkTopDown()
            .filter { it != root && it.name.lowercase().contains(q) }
            .toList()
    }

    /** Import an external file (already copied to a local temp file) into [relative]. */
    fun importFile(source: File, relative: String): File {
        require(source.isFile) { "Source is not a file" }
        val dst = resolve(relative)
        if (dst.exists()) throw IOException("Target exists: $relative")
        dst.parentFile?.mkdirs()
        source.copyTo(dst, overwrite = false)
        return dst
    }

    /** Export a file or folder to an external destination directory. */
    fun exportTo(relative: String, destDir: File): File {
        val src = resolve(relative)
        destDir.mkdirs()
        val dst = File(destDir, src.name)
        if (dst.exists()) throw IOException("Export target exists: ${dst.name}")
        if (src.isDirectory) src.copyRecursively(dst) else src.copyTo(dst)
        return dst
    }

    /** Zip the whole root into [backupFile]. */
    fun backup(backupFile: File) {
        backupFile.parentFile?.mkdirs()
        ZipOutputStream(backupFile.outputStream().buffered()).use { zos ->
            root.walkTopDown()
                .filter { it.isFile && it != backupFile.canonicalFile }
                .forEach { f ->
                    val entryName = f.relativeTo(root).path.replace(File.separatorChar, '/')
                    zos.putNextEntry(ZipEntry(entryName))
                    f.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                }
        }
    }

    /** Restore a backup zip into root. Rejects entries that would escape root. */
    fun restore(backupFile: File) {
        require(backupFile.isFile) { "Backup not found" }
        ZipInputStream(backupFile.inputStream().buffered()).use { zis ->
            generateSequence { zis.nextEntry }.forEach { entry ->
                if (!entry.isDirectory) {
                    val target = resolve(entry.name)
                    target.parentFile?.mkdirs()
                    target.outputStream().use { zis.copyTo(it) }
                }
                zis.closeEntry()
            }
        }
    }
}
