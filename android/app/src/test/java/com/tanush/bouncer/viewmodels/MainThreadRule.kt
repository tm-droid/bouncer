package com.tanush.bouncer.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import java.util.concurrent.Executors

/**
 * One real thread as `Dispatchers.Main`, for a view model that also works on other threads.
 *
 * On the phone Main is a single thread that never goes away, and the app relies on both. With
 * `Dispatchers.Unconfined` as Main, coroutines ran on several threads at once over [LiveActivityViewModel]'s plain
 * maps, and now and then a test timed out. And a view model still saving a list when its test ended had no Main to
 * come back to, so it never released `MatchCacheService`'s lock and the next test waited for good: that froze CI for
 * 25 minutes with a release waiting on it.
 *
 * So run the test's body with [run], and finish every view model with [end].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MainThreadRule : TestWatcher() {

    override fun starting(description: Description) = Dispatchers.setMain(thread)

    override fun finished(description: Description) = Dispatchers.resetMain()

    fun run(body: suspend CoroutineScope.() -> Unit) = runBlocking { withContext(thread, body) }

    /** Stops [viewModel] and waits until nothing of it is left running. */
    suspend fun end(viewModel: ViewModel) = viewModel.viewModelScope.coroutineContext.job.cancelAndJoin()

    private companion object {
        val thread = Executors.newSingleThreadExecutor { Thread(it, "test-main").apply { isDaemon = true } }
            .asCoroutineDispatcher()
    }
}
