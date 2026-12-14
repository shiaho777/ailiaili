import app.ailiaili.core.player.PlayerEngine;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import kotlin.coroutines.EmptyCoroutineContext;
import kotlinx.coroutines.BuildersKt;

public class WindowsPlayback {
    static void writeClip(Path file) throws IOException {
        try (var stream = Files.newOutputStream(file)) {
            stream.write("YUV4MPEG2 W160 H90 F25:1 Ip A1:1 C420jpeg\n".getBytes(StandardCharsets.US_ASCII));
            byte[] planes = new byte[160 * 90 * 3 / 2];
            Arrays.fill(planes, (byte) 128);
            for (int i = 0; i < 200; i++) {
                stream.write("FRAME\n".getBytes(StandardCharsets.US_ASCII));
                Arrays.fill(planes, 0, 160 * 90, (byte) (16 + i));
                stream.write(planes);
            }
        }
    }

    public static void main(String[] args) throws Exception {
        var file = Files.createTempFile("ailiaili playback ", ".y4m");
        var player = new PlayerEngine();
        try {
            writeClip(file);
            player.prepare();
            BuildersKt.runBlocking(EmptyCoroutineContext.INSTANCE, (scope, continuation) ->
                player.playFiles(file.toString(), null, 0, continuation));
            long deadline = System.nanoTime() + 20_000_000_000L;
            var first = player.peekImage();
            while (System.nanoTime() < deadline) {
                var frame = player.peekImage();
                if (first == null) first = frame;
                if (frame != null && first != frame && player.getCurrentPosition() >= 500) {
                    System.out.println("Decoded successive frames at " + player.getCurrentPosition() + " ms");
                    return;
                }
                Thread.sleep(50);
            }
            throw new AssertionError("No advancing video at " + player.getCurrentPosition() + " ms");
        } finally {
            player.release();
            Files.deleteIfExists(file);
        }
    }
}
