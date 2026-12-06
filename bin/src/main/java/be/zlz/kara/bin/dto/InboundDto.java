package be.zlz.kara.bin.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
@JsonPropertyOrder({"httpUrl", "mqttUrl", "mqttTopic"}) // Jackson 3 no longer orders properties like fields; keep the output of earlier versions
public class InboundDto {

    private String HttpUrl;

    private String MqttUrl;

    private String MqttTopic;

    public InboundDto(String httpUrl, String mqttUrl, String mqttTopic) {
        HttpUrl = httpUrl;
        MqttUrl = mqttUrl;
        MqttTopic = mqttTopic;
    }

    @JsonProperty("httpUrl")
    public String getHttpUrl() {
        return HttpUrl;
    }

    @JsonProperty("mqttUrl")
    public String getMqttUrl() {
        return MqttUrl;
    }

    @JsonProperty("mqttTopic")
    public String getMqttTopic() {
        return MqttTopic;
    }
}
