package app.ailiaili.core.player

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        current?.let(::attach)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val player = current
        if (player == null) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        attach(player)
        super.onStartCommand(intent, flags, startId)
        return START_NOT_STICKY
    }

    private fun attach(player: ExoPlayer) {
        if (session?.player === player) return
        detach()
        val launch = packageManager.getLaunchIntentForPackage(packageName)?.let {
            PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }
        val next = MediaSession.Builder(this, player)
            .apply { if (launch != null) setSessionActivity(launch) }
            .build()
        session = next
        addSession(next)
    }

    private fun detach() {
        val previous = session ?: return
        session = null
        removeSession(previous)
        previous.release()
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        detach()
        super.onDestroy()
    }

    companion object {
        private var current: ExoPlayer? = null
        private var instance: PlaybackService? = null

        internal fun start(context: Context, player: ExoPlayer) {
            current = player
            val service = instance
            if (service != null && service.session?.player === player) return
            service?.attach(player)
            try {
                context.startService(Intent(context, PlaybackService::class.java))
            } catch (_: IllegalStateException) {
                if (service == null) current = null
            }
        }

        internal fun stop(context: Context, player: ExoPlayer) {
            if (current !== player) return
            current = null
            instance?.detach()
            context.stopService(Intent(context, PlaybackService::class.java))
        }
    }
}
