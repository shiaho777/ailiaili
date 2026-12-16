package app.ailiaili.feature.messages

import androidx.compose.runtime.mutableStateMapOf
import app.ailiaili.core.data.BiliRepository
import app.ailiaili.core.data.PickedImage
import app.ailiaili.core.model.MESSAGE_IMAGE_LIMIT
import app.ailiaili.core.model.Session
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal sealed interface OutgoingMessage {
    data class Text(val value: String) : OutgoingMessage
    data class Image(val file: PickedImage) : OutgoingMessage
}

internal class FailedMessage(val message: OutgoingMessage, val reason: String)

internal class MessageOutbox(
    private val repo: BiliRepository,
    private val scope: CoroutineScope,
    private val byteLimit: Int = 2 * MESSAGE_IMAGE_LIMIT,
) {
    private val pending = mutableStateMapOf<Long, OutgoingMessage>()
    private val failed = mutableStateMapOf<Long, List<FailedMessage>>()
    private var imageBytes = 0

    private val OutgoingMessage.size get() = (this as? OutgoingMessage.Image)?.file?.bytes?.size ?: 0

    fun sending(id: Long) = pending[id] is OutgoingMessage.Text
    fun uploading(id: Long) = pending[id] is OutgoingMessage.Image
    fun failures(id: Long) = failed[id].orEmpty()

    fun dismiss(id: Long, failure: FailedMessage) {
        val list = failures(id)
        if (failure !in list) return
        imageBytes -= failure.message.size
        if (list.size == 1) failed.remove(id) else failed[id] = list - failure
    }

    fun deliver(id: Long, message: OutgoingMessage, sender: Session, onSent: () -> Unit): Boolean {
        if (id in pending || message.size > byteLimit - imageBytes) return false
        pending[id] = message
        imageBytes += message.size
        scope.launch {
            val result = try {
                when (message) {
                    is OutgoingMessage.Text -> repo.sendMsg(id, message.value, sender)
                    is OutgoingMessage.Image -> repo.sendMsgImage(id, message.file.bytes, message.file.name, sender)
                }
            } catch (e: CancellationException) {
                imageBytes -= message.size
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                pending.remove(id)
            }
            result.onSuccess {
                imageBytes -= message.size
                onSent()
            }.onFailure {
                failed[id] = failures(id) + FailedMessage(message, it.message ?: "发送失败")
            }
        }
        return true
    }
}
