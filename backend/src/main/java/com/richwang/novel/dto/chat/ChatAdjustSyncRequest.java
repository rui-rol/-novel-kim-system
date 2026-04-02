package com.richwang.novel.dto.chat;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ChatAdjustSyncRequest {
    @NotNull
    private Long conceiveId;
    @NotNull
    private Object aiResult;
}
