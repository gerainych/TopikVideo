package com.topikvideo.app.stream

import java.io.Closeable
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile

/**
 * Источник байтов для локального HTTP-сервера.
 * Позволяет абстрагировать файл на диске (сейчас) и по-кусковое чтение из libtorrent (позже).
 */
interface StreamSource : Closeable {

    /** Полный размер контента в байтах (0 — контент ещё не готов). */
    val length: Long

    val mimeType: String

    val displayName: String

    /** Открывает поток с позиции [offset] длиной [length] байт. */
    fun openRange(offset: Long, length: Long): InputStream

    override fun close() = Unit
}

/** Описание готового к стримингу файла торрента (передаётся из torrent-слоя в стриминг). */
data class StreamDescriptor(
    val id: String,
    val file: File,
    val length: Long,
    val mimeType: String,
    val displayName: String,
)

/**
 * Потоковое чтение файла на диске.
 * [declaredLength] — полный размер файла из метаданных торрента: пока libtorrent не дописал файл,
 * физический размер на диске может быть меньше, но клиенту нужно сообщать полный Content-Length.
 */
class FileStreamSource(
    private val file: File,
    override val mimeType: String = MimeTypes.MP4,
    private val declaredLength: Long = 0L,
) : StreamSource {

    override val displayName: String get() = file.name

    override val length: Long
        get() = when {
            declaredLength > 0L -> declaredLength
            file.exists() -> file.length()
            else -> 0L
        }

    override fun openRange(offset: Long, length: Long): InputStream {
        if (!file.exists()) throw IOException("Файл ещё не создан: ${file.absolutePath}")
        val raf = RandomAccessFile(file, "r")
        try {
            raf.seek(offset)
        } catch (error: IOException) {
            raf.close()
            throw error
        }
        return BoundedFileInputStream(raf, length)
    }
}

/** Читает не более [limit] байт из RandomAccessFile; закрывает файл при close(). */
private class BoundedFileInputStream(
    private val raf: RandomAccessFile,
    private var remaining: Long,
) : InputStream() {

    override fun read(): Int {
        if (remaining <= 0L) return -1
        val value = raf.read()
        if (value >= 0) remaining--
        return value
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (remaining <= 0L) return -1
        if (length == 0) return 0
        val toRead = minOf(length.toLong(), remaining).toInt()
        val read = raf.read(buffer, offset, toRead)
        if (read > 0) remaining -= read
        return read
    }

    override fun available(): Int = minOf(remaining, Int.MAX_VALUE.toLong()).toInt()

    override fun close() {
        raf.close()
    }
}

/** Определение MIME-типа видео по расширению файла. */
object MimeTypes {
    const val MP4 = "video/mp4"
    private const val MKV = "video/x-matroska"

    private val VIDEO_EXTENSIONS = setOf(
        "mp4", "m4v", "mov", "mkv", "webm", "avi", "ts", "m2ts", "flv", "wmv", "mpg", "mpeg", "3gp", "vob",
    )

    fun isVideo(fileName: String): Boolean =
        fileName.substringAfterLast('.', "").lowercase() in VIDEO_EXTENSIONS

    fun fromFileName(fileName: String): String = when (fileName.substringAfterLast('.', "").lowercase()) {
        "mp4", "m4v", "mov" -> MP4
        "mkv" -> MKV
        "webm" -> "video/webm"
        "avi" -> "video/x-msvideo"
        "ts", "m2ts" -> "video/mp2t"
        "flv" -> "video/x-flv"
        "wmv" -> "video/x-ms-wmv"
        "mpg", "mpeg" -> "video/mpeg"
        "3gp" -> "video/3gpp"
        else -> MP4
    }
}
