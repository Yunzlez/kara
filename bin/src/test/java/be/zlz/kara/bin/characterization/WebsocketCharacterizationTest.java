package be.zlz.kara.bin.characterization;

import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/** Live updates: the browser UI subscribes to new requests through STOMP over websockets. */
class WebsocketCharacterizationTest extends CharacterizationBase {

    private static class Stomp implements WebSocket.Listener {
        final BlockingQueue<String> frames = new LinkedBlockingQueue<>();
        private final StringBuilder partial = new StringBuilder();

        @Override
        public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
            partial.append(data);
            if (last) {
                frames.add(partial.toString());
                partial.setLength(0);
            }
            ws.request(1);
            return null;
        }

        @Override
        public void onOpen(WebSocket ws) {
            ws.request(1);
        }

        String next() throws InterruptedException {
            String f = frames.poll(10, TimeUnit.SECONDS);
            return f == null ? "<no frame within 10s>" : f.replace("\0", "<NUL>");
        }
    }

    @Test
    void stompNewRequestsAreBroadcast() throws Exception {
        Transcript t = transcript();
        String bin = newBin(t);
        Stomp listener = new Stomp();
        WebSocket ws = HttpClient.newHttpClient().newWebSocketBuilder()
                .buildAsync(URI.create("ws://localhost:" + port() + "/requestws"), listener).get(10, TimeUnit.SECONDS);
        ws.sendText("CONNECT\naccept-version:1.2\nhost:localhost\n\n\0", true).get();
        t.section("stomp connect response", cleanFrame(listener.next()));
        ws.sendText("SUBSCRIBE\nid:sub-0\ndestination:/topic/newrequests/" + bin + "\n\n\0", true).get();
        Thread.sleep(300);
        t.call("trigger request", "POST", "/bin/" + bin + "?q=1", Map.of("Content-Type", "application/json"), "{\"live\":true}");
        t.section("stomp message", cleanFrame(listener.next()));
        t.call("trigger second request on api route", "GET", "/api/v1/bins/" + bin);
        t.section("stomp message 2", cleanFrame(listener.next()));
        ws.sendClose(WebSocket.NORMAL_CLOSURE, "done").get(5, TimeUnit.SECONDS);
        Golden.check("websocket-stomp", t.text());
    }

    @Test
    void sockJsInfoEndpoint() {
        Transcript t = transcript();
        t.call("sockjs info", "GET", "/requestws/info");
        Golden.check("websocket-sockjs-info", t.text().replaceAll("\"entropy\" : -?\\d+", "\"entropy\" : <N>")
                .replaceAll("content-length: \\d+", "content-length: <N>"));
    }

    private static String cleanFrame(String f) {
        return f.replaceAll("message-id:[^\\n]+", "message-id:<ID>")
                .replaceAll("heart-beat:[^\\n]+", "heart-beat:<HB>")
                .replaceAll("(?m)^subscription:.*$", "subscription:<SUB>");
    }
}
