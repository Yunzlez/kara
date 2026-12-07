package be.zlz.kara.bin.util;

import be.zlz.kara.bin.exceptions.BadRequestException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

@Component
public class PagingUtils {

    private static int maxPageSize;

    public static Pageable getPageable(Integer page, Integer size) {
        if ((page != null && page < 0) || (size != null && size < 0)) {
            // used to surface as a 500 (IllegalArgumentException from PageRequest)
            throw new BadRequestException("The page and limit parameters must not be negative");
        }
        if (size == null || size > maxPageSize || size == 0) {
            size = maxPageSize;
        }
        if (page == null) {
            page = 0;
        }
        return PageRequest.of(page, size);
    }

    @Value("${max.page.size}")
    public void setMaxPageSize(int size){
        maxPageSize = size;
    }
}
