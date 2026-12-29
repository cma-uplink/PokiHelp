package app.pokihelp.core.data.sprites

import android.content.Context
import app.pokihelp.core.data.update.DownloadNote
import app.pokihelp.core.notify.Notifier
import app.pokihelp.core.notify.PICTURES_ID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.launch

/** The notification for [p]; null while nothing runs. */
fun pictureNote(p: SpriteProgress): DownloadNote? =
    if (!p.running || p.total <= 0) null else DownloadNote("Downloading pictures", "${p.saved} of ${p.total}", (p.saved * 100L / p.total).toInt(), running = true)

/**
 * The pictures a tap on Download fetches, as a silent Android notification: from the tap until all are saved or Stop. It moves once
 * per percent, and goes away while the download waits for a network.
 */
class PictureNotice(private val progress: StateFlow<SpriteProgress>, private val scope: CoroutineScope, private val show: (DownloadNote?) -> Unit) {
    private var job: Job? = null

    constructor(context: Context, sprites: SpriteDownloader, scope: CoroutineScope) : this(
        sprites.progress, scope, { Notifier.postDownload(context, it, Notifier.tapIntent(context, null), PICTURES_ID) },
    )

    @Synchronized fun follow() {
        job?.cancel()
        job = scope.launch {
            // The tap needs a moment to start the pass: what stood there before it says nothing.
            progress.dropWhile { !it.running }
                .transformWhile { emit(it); it.running || it.saved < it.total || it.extraBytes > 0 }
                .map(::pictureNote)
                .distinctUntilChanged { a, b -> a?.percent == b?.percent && (a == null) == (b == null) }
                .collect { show(it) }
        }
    }

    @Synchronized fun stop() {
        job?.cancel()
        job = null
        show(null)
    }
}
