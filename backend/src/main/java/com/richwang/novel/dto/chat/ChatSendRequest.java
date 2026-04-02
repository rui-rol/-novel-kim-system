package com.richwang.novel.dto.chat;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ChatSendRequest {
    @NotNull
    private Long conceiveId;
    @NotBlank
    private String message;
}
