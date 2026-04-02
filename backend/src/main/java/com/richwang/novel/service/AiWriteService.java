package com.richwang.novel.service;

import com.richwang.novel.entity.NovelConceive;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AiWriteService {

    private final ConceiveService conceiveService;
    private final KimClientService kimClientService;

    public Map<String, Object> continueWrite(Long userId, Long conceiveId, String text, String instruction) {
        NovelConceive conceive = conceiveService.checkOwner(userId, conceiveId);
        String prompt = """
                你是小说续写助手。根据构思和已有正文进行续写。
                构思：%s
                已有正文：%s
                额外要求：%s
                返回JSON：{"result":"续写内容"}
                """.formatted(conceive.getAiResultJson(), text, instruction == null ? "无" : instruction);
        String result = kimClientService.chat(List.of(
                new KimClientService.ChatMessage("system", "保持人物设定一致，文风自然。"),
                new KimClientService.ChatMessage("user", prompt)
        ), 0.3, true);
        return Map.of("result", conceiveService.parseOrRaw(result));
    }

    public Map<String, Object> polish(Long userId, Long conceiveId, String text, String instruction) {
        NovelConceive conceive = conceiveService.checkOwner(userId, conceiveId);
        String prompt = """
                你是小说润色助手。保持剧情不变，提升表达与节奏。
                构思：%s
                原文：%s
                要求：%s
                返回JSON：{"result":"润色后内容"}
                """.formatted(conceive.getAiResultJson(), text, instruction == null ? "无" : instruction);
        String result = kimClientService.chat(List.of(
                new KimClientService.ChatMessage("system", "保持人物口吻一致，不改变关键事实。"),
                new KimClientService.ChatMessage("user", prompt)
        ), 0.3, true);
        return Map.of("result", conceiveService.parseOrRaw(result));
    }
}
