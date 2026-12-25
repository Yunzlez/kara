package be.zlz.kara.bin.characterization;

import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.test.context.TestPropertySource;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * MQTT in and out against a real broker. Needs KARA_TEST_MQTT_URL (for example tcp://127.0.0.1:1883) in addition to
 * the database variables; skipped otherwise.
 */
@EnabledIfEnvironmentVariable(named = "KARA_TEST_MQTT_URL", matches = ".+")
@TestPropertySource(properties = {"mqtt.enabled=true", "mqtt.broker.url=${KARA_TEST_MQTT_URL}", "mqtt.clientid=kara-characterization"})
class MqttCharacterizationTest extends CharacterizationBase {

    @Test
    void mqttMessagesBecomeRequestsAndRequestsArePublished() throws Exception {
        String url = System.getenv("KARA_TEST_MQTT_URL");
        Transcript t = transcript();
        String bin = newBin(t);

        BlockingQueue<String> published = new LinkedBlockingQueue<>();
        MqttClient client = new MqttClient(url, "kara-characterization-peer", new MemoryPersistence());
        client.connect();
        client.subscribe("/log/" + bin, 1, (topic, message) -> published.add(topic + " :: " + new String(message.getPayload(), StandardCharsets.UTF_8)));
        Thread.sleep(500);

        // HTTP request with a body is pushed to /log/<bin>
        t.call("http request with body", "POST", "/bin/" + bin, Map.of("Content-Type", "text/plain"), "from http");
        String fromHttp = published.poll(10, TimeUnit.SECONDS);
        // asserted, not only recorded: a missing message was once recorded as the expected outcome
        assertEquals("/log/" + bin + " :: from http", fromHttp);
        t.section("published to /log/<bin>", fromHttp);
        // a request without a body is not published
        t.call("http request without body", "GET", "/bin/" + bin);
        t.section("published for empty body (expect none)", String.valueOf(published.poll(2, TimeUnit.SECONDS)));

        // a message published to /bin/<bin> is stored as a request
        MqttMessage message = new MqttMessage("hello from mqtt".getBytes(StandardCharsets.UTF_8));
        message.setQos(1);
        client.publish("/bin/" + bin, message);
        MqttMessage unknown = new MqttMessage("for nobody".getBytes(StandardCharsets.UTF_8));
        unknown.setQos(1);
        client.publish("/bin/does-not-exist", unknown);
        String fromMqtt = published.poll(10, TimeUnit.SECONDS);
        assertEquals("/log/" + bin + " :: hello from mqtt", fromMqtt);
        t.section("mqtt message published to /log/<bin>", fromMqtt);
        t.section("anything else published (expect none)", String.valueOf(published.poll(2, TimeUnit.SECONDS)));
        client.disconnect();
        client.close();

        t.call("logs show the mqtt request", "GET", "/api/v1/bins/" + bin + "/logs?limit=10");
        t.section("db: requests", dump("select id, method, protocol, body, mqtt from request order by id"));
        t.section("db: metrics", dump("select counts_key, counts from request_metric_counts order by counts_key"));
        Golden.check("mqtt-broker", t.text()
                .replaceAll("\"timestamp\" : \"?\\d{10,}\"?", "\"timestamp\" : <EPOCH>")
                .replaceAll("\"mqtt_id\" : \"[^\"]+\"", "\"mqtt_id\" : <ID>"));
    }
}
