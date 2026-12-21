package com.path.player.library

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.util.Locale

data class LibraryVideo(
    val uri: String,
    val displayName: String,
    val sizeBytes: Long,
    val lastModified: Long,
    /** Best-effort folder label. Null when the provider does not expose a path. */
    val relativePath: String? = null,
    /** MediaStore volume (for example `external_primary`); null for SAF-only entries. */
    val volumeName: String? = null
)

object MediaFolderScanner {
    private val videoExtensions = setOf(
        "mp4", "m4v", "mkv", "webm", "mov", "avi", "3gp",
        "ts", "mts", "m2ts", "mpg", "mpeg", "flv", "wmv", "ogv"
    )

    fun isSupportedVideo(displayName: String, mimeType: String?): Boolean {
        val extension = displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return extension in videoExtensions || mimeType?.startsWith("video/", ignoreCase = true) == true
    }

    fun scan(
        context: Context,
        treeUri: Uri,
        maxDepth: Int = 8,
        maxItems: Int = 10_000,
        /** Cooperative cancellation: checked between directories so a superseded walk stops. */
        shouldContinue: () -> Boolean = { true }
    ): List<LibraryVideo> {
        require(maxDepth >= 0) { "Maximum folder depth cannot be negative" }
        require(maxItems in 1..10_000) { "Maximum item count is outside the safe range" }

        fun ensureContinuing() {
            if (!shouldContinue()) {
                throw java.util.concurrent.CancellationException("Folder scan was superseded.")
            }
        }

        val root = try {
            DocumentFile.fromTreeUri(context, treeUri)
        } catch (error: SecurityException) {
            throw IllegalStateException("دسترسی پوشه لغو شده است؛ پوشه را دوباره انتخاب کن.", error)
        } catch (error: RuntimeException) {
            throw IllegalStateException("پوشه قابل بازشدن نیست؛ دسترسی آن را دوباره بررسی کن.", error)
        } ?: throw IllegalStateException("پوشه انتخاب‌شده دیگر در دسترس نیست؛ آن را دوباره انتخاب کن.")

        val isRootDirectory = try {
            root.isDirectory
        } catch (error: RuntimeException) {
            throw IllegalStateException("امکان بررسی پوشه انتخاب‌شده وجود ندارد؛ آن را دوباره انتخاب کن.", error)
        }
        if (!isRootDirectory) {
            throw IllegalStateException("مسیر انتخاب‌شده یک پوشه معتبر نیست؛ پوشه را دوباره انتخاب کن.")
        }

        val visitedDirectories = HashSet<String>()
        val videos = ArrayList<LibraryVideo>()
        val maxVisitedDirectories = 20_000

        fun listChildren(directory: DocumentFile): Array<DocumentFile> = try {
            directory.listFiles()
        } catch (error: SecurityException) {
            throw IllegalStateException("دسترسی یکی از پوشه‌های انتخاب‌شده لغو شده است؛ پوشه را دوباره انتخاب کن.", error)
        } catch (error: RuntimeException) {
            throw IllegalStateException("یکی از پوشه‌های انتخاب‌شده قابل خواندن نیست؛ دسترسی آن را بررسی کن.", error)
        }

        // Beyond the configured depth, use an iterative walk. A provider may
        // expose an extremely deep tree; recursion here could overflow the stack.
        fun containsVideoBeyondLimit(directory: DocumentFile): Boolean {
            val pending = java.util.ArrayDeque<DocumentFile>()
            pending.addLast(directory)
            while (pending.isNotEmpty()) {
                ensureContinuing()
                val current = pending.removeLast()
                if (!visitedDirectories.add(current.uri.toString())) continue
                if (visitedDirectories.size > maxVisitedDirectories) {
                    throw IllegalStateException(
                        "ساختار پوشه‌ها بیش از حد پیچیده است؛ برای اسکن امن، پوشه محدودتری انتخاب کن."
                    )
                }
                for (child in listChildren(current)) {
                    try {
                        when {
                            child.isDirectory -> pending.addLast(child)
                            child.isFile -> {
                                if (isSupportedVideo(child.name.orEmpty(), child.type)) return true
                            }
                        }
                    } catch (error: IllegalStateException) {
                        throw error
                    } catch (error: SecurityException) {
                        throw IllegalStateException(
                            "دسترسی به یکی از فایل‌ها یا زیرپوشه‌ها هنگام بررسی عمق پوشه از بین رفت؛ پوشه را دوباره انتخاب کن.",
                            error
                        )
                    } catch (error: RuntimeException) {
                        throw IllegalStateException(
                            "بررسی یکی از فایل‌ها یا زیرپوشه‌ها ناموفق بود؛ برای جلوگیری از نمایش کتابخانه ناقص، اسکن متوقف شد.",
                            error
                        )
                    }
                }
            }
            return false
        }

        fun visit(directory: DocumentFile, depth: Int, path: String) {
            ensureContinuing()
            if (depth > maxDepth) {
                if (containsVideoBeyondLimit(directory)) {
                    throw IllegalStateException(
                        "اسکن به محدودیت عمق پوشه رسید؛ برای نمایش کامل‌تر، پوشه اصلی‌تری انتخاب کن."
                    )
                }
                return
            }
            if (!visitedDirectories.add(directory.uri.toString())) return
            if (visitedDirectories.size > maxVisitedDirectories) {
                throw IllegalStateException(
                    "تعداد پوشه‌های تو در تو از سقف امن اسکن بیشتر است؛ پوشه محدودتری انتخاب کن."
                )
            }

            val children = listChildren(directory)

            for (child in children) {
                ensureContinuing()
                try {
                    when {
                        child.isDirectory -> {
                            val childName = child.name.orEmpty()
                            val childPath = when {
                                childName.isBlank() -> path
                                path.isBlank() -> childName
                                else -> "$path/$childName"
                            }
                            visit(child, depth + 1, childPath)
                        }
                        child.isFile -> {
                            val name = child.name.orEmpty()
                            if (isSupportedVideo(name, child.type)) {
                                if (videos.size >= maxItems) {
                                    throw IllegalStateException(
                                        "تعداد ویدیوها از سقف امن اسکن ($maxItems) بیشتر است؛ یک پوشه محدودتر انتخاب کن."
                                    )
                                }
                                videos += LibraryVideo(
                                    uri = child.uri.toString(),
                                    displayName = name.ifBlank { "Video" },
                                    sizeBytes = child.length().coerceAtLeast(0L),
                                    lastModified = child.lastModified().coerceAtLeast(0L),
                                    relativePath = path.takeIf { it.isNotBlank() }
                                )
                            }
                        }
                    }
                } catch (error: IllegalStateException) {
                    throw error
                } catch (error: SecurityException) {
                    throw IllegalStateException(
                        "دسترسی به یکی از فایل‌ها یا زیرپوشه‌ها هنگام اسکن از بین رفت؛ پوشه را دوباره انتخاب کن.",
                        error
                    )
                } catch (error: RuntimeException) {
                    throw IllegalStateException(
                        "خواندن یکی از فایل‌ها یا زیرپوشه‌ها ناموفق بود؛ برای جلوگیری از نمایش کتابخانه ناقص، اسکن متوقف شد.",
                        error
                    )
                }
            }
        }

        visit(root, 0, root.name.orEmpty())
        return videos.sortedWith(
            compareByDescending<LibraryVideo> { it.lastModified }
                .thenBy { it.displayName.lowercase(Locale.ROOT) }
                .thenBy { it.uri }
        )
    }
}
