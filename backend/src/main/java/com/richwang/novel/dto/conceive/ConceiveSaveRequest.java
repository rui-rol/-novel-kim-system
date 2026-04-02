package com.richwang.novel.dto.conceive;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ConceiveSaveRequest {
    @NotNull
    private Long id;
    @NotNull
    private Object aiResult;
}
