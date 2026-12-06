package be.zlz.kara.bin.domain;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import org.springframework.http.HttpMethod;

import java.util.List;

/**
 * Request.method has always been persisted as the ordinal of Spring's HttpMethod enum (Spring 5). In Spring 6
 * HttpMethod is no longer an enum, so the ordinals are frozen here to keep existing rows readable.
 * Do not reorder or insert entries, only ever append.
 */
@Converter
public class HttpMethodConverter implements AttributeConverter<HttpMethod, Integer> {

    private static final List<String> ORDINALS = List.of("GET", "HEAD", "POST", "PUT", "PATCH", "DELETE", "OPTIONS", "TRACE");

    @Override
    public Integer convertToDatabaseColumn(HttpMethod method) {
        if (method == null) {
            return null;
        }
        int ordinal = ORDINALS.indexOf(method.name());
        if (ordinal < 0) {
            throw new IllegalArgumentException("Cannot store HTTP method " + method.name());
        }
        return ordinal;
    }

    @Override
    public HttpMethod convertToEntityAttribute(Integer ordinal) {
        return ordinal == null ? null : HttpMethod.valueOf(ORDINALS.get(ordinal));
    }
}
