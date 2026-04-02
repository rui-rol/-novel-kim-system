package com.richwang.novel.dto.ai;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AiWriteRequest {
    @NotNull
    private Long conceiveId;
    @NotBlank
    private String text;
    private String instruction;
}
