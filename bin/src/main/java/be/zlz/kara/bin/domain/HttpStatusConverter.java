package be.zlz.kara.bin.domain;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import org.springframework.http.HttpStatus;

/**
 * Reply.code has always been persisted as the ordinal of Spring's HttpStatus enum (Spring 5.3). Later Spring versions
 * reorder, add and remove constants, so the 5.3 ordinals are frozen here to keep existing rows readable.
 * The array index is the stored ordinal, the value the HTTP status code. Do not reorder or insert entries.
 */
@Converter
public class HttpStatusConverter implements AttributeConverter<HttpStatus, Integer> {

    private static final int[] CODE_BY_ORDINAL = {
            100, 101, 102, 103,                                                                       // 0-3
            200, 201, 202, 203, 204, 205, 206, 207, 208, 226,                                         // 4-13
            300, 301, 302, 302, 303, 304, 305, 307, 308,                                              // 14-22 (17 = MOVED_TEMPORARILY, same code as 16)
            400, 401, 402, 403, 404, 405, 406, 407, 408, 409, 410, 411, 412,                          // 23-35
            413, 413, 414, 414,                                                                       // 36-39 (37 and 39 are the deprecated aliases)
            415, 416, 417, 418, 419, 420, 421, 422, 423, 424, 425, 426, 428, 429, 431, 451,           // 40-55
            500, 501, 502, 503, 504, 505, 506, 507, 508, 509, 510, 511                                // 56-67
    };

    @Override
    public Integer convertToDatabaseColumn(HttpStatus status) {
        if (status == null) {
            return null;
        }
        for (int ordinal = 0; ordinal < CODE_BY_ORDINAL.length; ordinal++) {
            if (CODE_BY_ORDINAL[ordinal] == status.value()) {
                return ordinal; // first match, which is what Spring 5.3's HttpStatus.valueOf(int) returned
            }
        }
        throw new IllegalArgumentException("Cannot store HTTP status " + status.value());
    }

    @Override
    public HttpStatus convertToEntityAttribute(Integer ordinal) {
        return ordinal == null ? null : HttpStatus.valueOf(CODE_BY_ORDINAL[ordinal]);
    }
}
