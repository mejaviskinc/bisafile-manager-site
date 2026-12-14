package site.bisabikinweb.filemanager

import android.content.ContentResolver
import androidx.documentfile.provider.DocumentFile
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * SAF-backed operations. Every destination is created inside a user-selected tree.
 * ZIP extraction rejects absolute paths and parent traversal entries.
 */
object FileOperations {
    fun createZip(resolver: ContentResolver, sources: List<DocumentFile>, destination: DocumentFile, zipName: String): DocumentFile {
        require(zipName.endsWith(".zip", ignoreCase = true)) { "Nama arsip harus berakhiran .zip" }
        require(destination.findFile(zipName) == null) { "File tujuan sudah ada: $zipName" }
        val target = destination.createFile("application/zip", zipName)
            ?: error("Tidak dapat membuat file ZIP")
        try {
            resolver.openOutputStream(target.uri)?.use { raw ->
                ZipOutputStream(BufferedOutputStream(raw)).use { zip ->
                    sources.forEach { source -> addToZip(resolver, source, source.name ?: "file", zip) }
                }
            } ?: error("Tidak dapat membuka file tujuan")
            return target
        } catch (e: Exception) {
            target.delete()
            throw e
        }
    }

    private fun addToZip(resolver: ContentResolver, file: DocumentFile, path: String, zip: ZipOutputStream) {
        if (file.isDirectory) {
            val folderPath = if (path.endsWith("/")) path else "$path/"
            zip.putNextEntry(ZipEntry(folderPath))
            zip.closeEntry()
            file.listFiles().forEach { child ->
                addToZip(resolver, child, "$folderPath${child.name ?: "item"}", zip)
            }
        } else {
            zip.putNextEntry(ZipEntry(path))
            resolver.openInputStream(file.uri)?.use { input -> input.copyTo(zip) }
                ?: error("Tidak dapat membaca ${file.name}")
            zip.closeEntry()
        }
    }

    fun extractZip(resolver: ContentResolver, archive: DocumentFile, destination: DocumentFile): Int {
        var extracted = 0
        resolver.openInputStream(archive.uri)?.use { raw ->
            ZipInputStream(BufferedInputStream(raw)).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    val safe = entry.name.replace('\\', '/')
                    require(!safe.startsWith("/") && !safe.split('/').any { it == ".." } && !safe.contains(':')) {
                        "Arsip berisi jalur file yang tidak aman"
                    }
                    val parts = safe.split('/').filter { it.isNotBlank() && it != "." }
                    if (parts.isEmpty()) { zip.closeEntry(); continue }
                    var parent = destination
                    parts.dropLast(1).forEach { segment ->
                        parent = parent.findFile(segment) ?: parent.createDirectory(segment)
                        ?: error("Tidak dapat membuat folder $segment")
                    }
                    val leaf = parts.last()
                    if (entry.isDirectory) {
                        parent.findFile(leaf) ?: parent.createDirectory(leaf)
                    } else {
                        require(parent.findFile(leaf) == null) { "File tujuan sudah ada: $leaf" }
                        val output = parent.createFile("application/octet-stream", leaf)
                            ?: error("Tidak dapat membuat $leaf")
                        resolver.openOutputStream(output.uri)?.use { sink -> zip.copyTo(sink) }
                            ?: error("Tidak dapat menulis $leaf")
                        extracted++
                    }
                    zip.closeEntry()
                }
            }
        } ?: error("Tidak dapat membuka arsip")
        return extracted
    }

    fun copy(resolver: ContentResolver, source: DocumentFile, destination: DocumentFile): DocumentFile {
        val name = source.name ?: "item"
        return if (source.isDirectory) {
            val folder = destination.createDirectory(name) ?: error("Folder tujuan sudah ada atau tidak dapat dibuat: $name")
            source.listFiles().forEach { copy(resolver, it, folder) }
            folder
        } else {
            val output = destination.createFile(source.type ?: "application/octet-stream", name)
                ?: error("Tidak dapat membuat salinan: $name")
            resolver.openInputStream(source.uri)?.use { input ->
                resolver.openOutputStream(output.uri)?.use { sink -> input.copyTo(sink) }
                    ?: error("Tidak dapat menulis salinan: $name")
            } ?: error("Tidak dapat membaca sumber: $name")
            output
        }
    }
}
