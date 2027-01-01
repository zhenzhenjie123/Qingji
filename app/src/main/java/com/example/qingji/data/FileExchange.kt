package com.example.qingji.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

private const val MAX_BACKUP_FILE_BYTES = 64L * 1024L * 1024L

suspend fun writeBackupToUri(context: Context, uri: Uri, jsonText: String): Result<Unit> =
    withContext(Dispatchers.IO) {
        runCatching {
            val output = context.contentResolver.openOutputStream(uri, "wt")
                ?: throw AppValidationException("无法打开所选位置写入备份")
            output.use { stream ->
                stream.write(jsonText.toByteArray(StandardCharsets.UTF_8))
                stream.flush()
            }
            Unit
        }
    }

suspend fun readBackupFromUri(context: Context, uri: Uri): Result<String> =
    withContext(Dispatchers.IO) {
        runCatching {
            val input = context.contentResolver.openInputStream(uri)
                ?: throw AppValidationException("无法打开所选的备份文件")
            val bytes = input.use { stream ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0L
                while (true) {
                    val read = stream.read(buffer)
                    if (read == -1) break
                    total += read
                    if (total > MAX_BACKUP_FILE_BYTES) {
                        throw AppValidationException("备份文件过大，无法读取")
                    }
                    output.write(buffer, 0, read)
                }
                output.toByteArray()
            }
            String(bytes, StandardCharsets.UTF_8)
        }
    }
