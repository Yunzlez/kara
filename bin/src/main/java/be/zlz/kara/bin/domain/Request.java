package be.zlz.kara.bin.domain;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import com.fasterxml.jackson.annotation.JsonIgnore;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import org.springframework.http.HttpMethod;

import jakarta.persistence.*;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

@Entity
@JsonPropertyOrder({"id", "method", "requestTime", "body", "headers", "protocol", "queryParams", "mqtt"}) // Jackson 3 no longer orders properties like fields; keep the output of earlier versions
public class Request {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;

    @Convert(converter = HttpMethodConverter.class)
    private HttpMethod method;

    @Temporal(TemporalType.TIMESTAMP)
    private Date requestTime;

    @Lob
    @Column(length = 100000, columnDefinition = "LONGTEXT") // matches the Flyway schema; Hibernate 6 would otherwise shrink it to text
    private String body;

    @ElementCollection(targetClass = String.class)
    @MapKeyClass(String.class)
    @CollectionTable(name = "request_headers", joinColumns = @JoinColumn(name = "request_id", foreignKey = @ForeignKey(name = "FKc9wymaidy6sgqif8bo5qsch5u")))
    @Column(name="headers", length = 1000, columnDefinition = "TEXT")
    private Map<String, String> headers;

    private String protocol;

    @ElementCollection(targetClass = String.class)
    @MapKeyClass(String.class)
    @CollectionTable(name = "request_query_params", joinColumns = @JoinColumn(name = "request_id", foreignKey = @ForeignKey(name = "FKaayt0oyc79ti5akoj5uhy8cri")))
    @Column(name = "query_params", columnDefinition = "text") // production has text here; Hibernate 6 would shrink it to varchar(255)
    private Map<String, String> queryParams;

    @ManyToOne
    @JoinColumn(name = "bin_id", foreignKey = @ForeignKey(name = "FK9acuxqw13ffbi1bqrs8axshga"))
    @JsonIgnore
    private Bin bin;

    private boolean mqtt;

    //todo builder
    public Request(HttpMethod method, String body, String protocol, Map<String, String> headers) {
        this.method = method;
        this.body = body;
        this.protocol = protocol;
        this.headers = headers;

        this.requestTime = new Date();

        queryParams = new HashMap<>();
    }

    public Request() {
        queryParams = new HashMap<>();

        this.requestTime = new Date();
    }

    public long getId() {
        return id;
    }

    public Map<String, String> getHeaders() {
        return headers;
    }

    public void setHeaders(Map<String, String> headers) {
        this.headers = headers;
    }

    public Map<String, String> getQueryParams() {
        return queryParams;
    }

    public String getProtocol() {
        return protocol;
    }

    public void setProtocol(String protocol) {
        this.protocol = protocol;
    }

    @JsonSerialize(using = ToStringSerializer.class) // HttpMethod is a class since Spring 6, keep the JSON as the plain name
    public HttpMethod getMethod() {
        return method;
    }

    public void setMethod(String method) {
        switch (method) {
            case "GET":
                this.method = HttpMethod.GET;
                break;
            case "POST":
                this.method = HttpMethod.POST;
                break;
            case "PUT":
                this.method = HttpMethod.PUT;
                break;
            case "DELETE":
                this.method = HttpMethod.DELETE;
                break;
            default:
                this.method = HttpMethod.PATCH;
                break;
        }
    }

    public String getBody() {
        return body;
    }

    public void setBody(String body) {
        this.body = body;
    }

    public Bin getBin() {
        return bin;
    }

    public void setBin(Bin bin) {
        this.bin = bin;
    }

    public void setQueryParams(Map<String, String> queryParams) {
        this.queryParams = queryParams;
    }

    public Date getRequestTime() {
        return requestTime;
    }

    public void setRequestTime(Date requestTime) {
        this.requestTime = requestTime;
    }

    public boolean isMqtt() {
        return mqtt;
    }

    public void setMqtt(boolean mqtt) {
        this.mqtt = mqtt;
    }

    @Override
    public String toString() {
        return "Request{" +
                "id=" + id +
                ", method=" + method +
                ", body='" + body + '\'' +
                ", headers=" + headers +
                ", protocol='" + protocol + '\'' +
                ", queryParams=" + queryParams +
                ", bin=" + bin +
                '}';
    }
}
