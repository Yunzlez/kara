package be.zlz.kara.bin.dto;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;
@JsonPropertyOrder({"binName", "requestCounts"}) // Jackson 3 no longer orders properties like fields; keep the output of earlier versions
public class BinListDto {

    private String binName;

    private RequestCountDto requestCounts;

    public BinListDto(String binName, RequestCountDto requestCounts) {
        this.binName = binName;
        this.requestCounts = requestCounts;
    }

    public String getBinName() {
        return binName;
    }

    public RequestCountDto getRequestCounts() {
        return requestCounts;
    }
}
