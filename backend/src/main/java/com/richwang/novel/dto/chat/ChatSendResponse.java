package com.richwang.novel.dto.chat;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class ChatSendResponse {
    private String reply;
    private Object patch;
}
