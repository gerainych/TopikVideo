package com.topikvideo.app.torrent

import com.topikvideo.app.domain.model.EpisodeRef
import com.topikvideo.app.stream.MimeTypes
import com.topikvideo.app.stream.StreamDescriptor
import java.io.File
import org.libtorrent4j.FileStorage
import org.libtorrent4j.Priority
import org.libtorrent4j.TorrentFlags
import org.libtorrent4j.TorrentHandle

/**
 * Настройка последовательного скачивания для стриминга:
 * 1. Основным файлом считается самый большой видеофайл раздачи.
 * 2. Первые и последние [EDGE_PIECES] кусков основного файла получают TOP_PRIORITY —
 *    это ускоряет старт воспроизведения и чтение индекса/конца файла (MKV, MP4 moov).
 * 3. Включается sequential download строго в пределах основного файла (голова → хвост).
 */
object TorrentStreamingPriorities {

    private const val EDGE_PIECES = 4

    /** Применяет приоритеты к торренту. Безопасно вызывать повторно. */
    fun apply(handle: TorrentHandle, episode: EpisodeRef? = null) {
        val info = runCatching { handle.torrentFile() }.getOrNull() ?: return
        val files = info.files()
        val mainIndex = findMainFileIndex(files, episode)
        if (mainIndex < 0) return

        // Основной файл — в приоритете, остальные (сэмплы, субтитры и т.п.) — низкий приоритет.
        val filePriorities = Array(files.numFiles()) { index ->
            if (index == mainIndex) Priority.TOP_PRIORITY else Priority.LOW
        }
        handle.prioritizeFiles(filePriorities)

        val firstPiece = files.pieceIndexAtFile(mainIndex)
        val lastPiece = files.lastPieceIndexAtFile(mainIndex)
        if (firstPiece < 0 || lastPiece < firstPiece) return

        val pieceCount = lastPiece - firstPiece + 1
        val edgeCount = minOf(EDGE_PIECES, pieceCount)
        for (offset in 0 until edgeCount) {
            handle.piecePriority(firstPiece + offset, Priority.TOP_PRIORITY)
            handle.piecePriority(lastPiece - offset, Priority.TOP_PRIORITY)
        }

        // setFlags заменяет набор флагов, поэтому объединяем с текущими.
        handle.setFlags(handle.flags.or_(TorrentFlags.SEQUENTIAL_DOWNLOAD))
        // Последовательная загрузка только внутри основного файла.
        handle.setSequentialRange(firstPiece, lastPiece)
    }

    /** Индекс файла серии [episode] (иначе самого большого видео) или -1, если видео нет. */
    fun findMainFileIndex(files: FileStorage, episode: EpisodeRef? = null): Int {
        val videos = (0 until files.numFiles())
            .filter { !files.padFileAt(it) && MimeTypes.isVideo(files.fileName(it)) }
            .map { EpisodeFilePicker.VideoFile(it, files.filePath(it), files.fileSize(it)) }
        return EpisodeFilePicker.pick(videos, episode)
    }

    /** Описание основного файла торрента для регистрации в локальном HTTP-сервере. */
    fun mainFile(handle: TorrentHandle, episode: EpisodeRef? = null): StreamDescriptor? {
        val info = runCatching { handle.torrentFile() }.getOrNull() ?: return null
        val files = info.files()
        val index = findMainFileIndex(files, episode)
        if (index < 0) return null
        val fileName = files.fileName(index)
        val file = File(handle.savePath(), files.filePath(index))
        return StreamDescriptor(
            id = handle.infoHash().toHex(),
            file = file,
            length = files.fileSize(index),
            mimeType = MimeTypes.fromFileName(fileName),
            displayName = fileName,
        )
    }
}
