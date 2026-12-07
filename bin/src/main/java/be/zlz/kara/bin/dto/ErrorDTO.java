package be.zlz.kara.bin.dto;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;
@JsonPropertyOrder({"code", "message"}) // Jackson 3 no longer orders properties like fields; keep the output of earlier versions
public class ErrorDTO {

    private String code;

    private String message;

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public ErrorDTO(String code, String message) {
        this.code = code;
        this.message = message;
    }
}
