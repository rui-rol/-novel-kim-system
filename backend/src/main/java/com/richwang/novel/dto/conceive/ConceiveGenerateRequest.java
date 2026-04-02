package com.richwang.novel.dto.conceive;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ConceiveGenerateRequest {
    @NotBlank
    private String theme;
    @NotBlank
    private String content;
    @NotBlank
    private String style;
    @NotBlank
    private String endingType;
}
