package com.example.qingji.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.qingji.data.QingjiRepository
import kotlinx.coroutines.CancellationException

sealed interface Resource<out T> {
    object Loading : Resource<Nothing>
    data class Ready<T>(val value: T) : Resource<T>
    data class Failed(val message: String) : Resource<Nothing>
}

class ResourceLoad<T>(
    val state: Resource<T>,
    val retry: () -> Unit
)

/**
 * Observes the repository write version and (re)loads data for the given keys.
 * The previous value is cleared while a new month/key loads to avoid showing
 * stale figures under a fresh heading.
 */
@Composable
fun <T> loadResource(
    repository: QingjiRepository,
    vararg keys: Any?,
    load: suspend () -> T
): ResourceLoad<T> {
    val version by repository.version.collectAsState()
    var attempt by remember { mutableIntStateOf(0) }
    var state by remember { mutableStateOf<Resource<T>>(Resource.Loading) }
    LaunchedEffect(version, attempt, *keys) {
        state = Resource.Loading
        state = try {
            Resource.Ready(load())
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Resource.Failed("加载没有完成，请稍后再试")
        }
    }
    return ResourceLoad(state) { attempt += 1 }
}
