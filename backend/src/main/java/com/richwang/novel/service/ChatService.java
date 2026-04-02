package com.richwang.novel.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.richwang.novel.common.BusinessException;
import com.richwang.novel.dto.chat.ChatSendResponse;
import com.richwang.novel.entity.AiChatRecord;
import com.richwang.novel.entity.NovelConceive;
import com.richwang.novel.mapper.AiChatRecordMapper;
import com.richwang.novel.mapper.NovelConceiveMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 对话微调服务：处理聊天、补丁同步、会话记录。
 */
@Service
@RequiredArgsConstructor
public class ChatService {

    private final ConceiveService conceiveService;
    private final NovelConceiveMapper conceiveMapper;
    private final AiChatRecordMapper aiChatRecordMapper;
    private final KimClientService kimClientService;
    private final RedisSupportService redisSupportService;
    private final ObjectMapper objectMapper;

    /**
     * 发送微调指令：带上下文调用模型，返回回复与 patch。
     */
    public ChatSendResponse send(Long userId, Long conceiveId, String message, int maxDailyCalls) {
        long count = redisSupportService.increaseDailyCount("kim:daily", userId);
        if (count > maxDailyCalls) {
            throw new BusinessException(429, "今日Kimi调用次数已达上限");
        }

        NovelConceive conceive = conceiveService.checkOwner(userId, conceiveId);
        String ctxKey = "kim:chat:ctx:" + conceiveId;
        List<String> context = redisSupportService.getContext(ctxKey);

        String prompt = """
                当前构思JSON如下：
                %s

                历史微调上下文：%s
                用户指令：%s

                请返回JSON对象，包含字段：assistantReply(string), patch(object)
                patch仅包含需要改动的模块。
                """.formatted(conceive.getAiResultJson(), context, message);

        String aiJson = kimClientService.chat(List.of(
                new KimClientService.ChatMessage("system", "你是小说设定微调助手，必须基于已有设定，不得脱离世界观。"),
                new KimClientService.ChatMessage("user", prompt)
        ), 0.5, true);

        Object parsed = conceiveService.parseOrRaw(aiJson);
        String reply;
        Object patch;
        if (parsed instanceof Map<?, ?> rawMap) {
            @SuppressWarnings("unchecked")
            Map<String, Object> map = (Map<String, Object>) rawMap;
            Object replyObj = map.get("assistantReply");
            reply = replyObj == null ? "已生成微调建议" : String.valueOf(replyObj);
            patch = map.containsKey("patch") ? map.get("patch") : map;
        } else {
            reply = "已生成微调建议";
            patch = parsed;
        }

        AiChatRecord record = new AiChatRecord();
        record.setConceiveId(conceiveId);
        record.setUserMsg(message);
        record.setAiReply(reply);
        record.setChatType("ADJUST");
        aiChatRecordMapper.insert(record);

        context.add("U:" + message);
        context.add("A:" + reply);
        if (context.size() > 20) {
            context = context.subList(context.size() - 20, context.size());
        }
        redisSupportService.saveContext(ctxKey, context, Duration.ofHours(2));

        return new ChatSendResponse(reply, patch);
    }

    public List<AiChatRecord> records(Long userId, Long conceiveId) {
        conceiveService.checkOwner(userId, conceiveId);
        return aiChatRecordMapper.selectList(
                new LambdaQueryWrapper<AiChatRecord>()
                        .eq(AiChatRecord::getConceiveId, conceiveId)
                        .orderByAsc(AiChatRecord::getCreateTime));
    }

    /**
     * 用户点击“确认同步”后，将合并结果落库并提升版本号。
     */
    public void sync(Long userId, Long conceiveId, Object aiResult) {
        NovelConceive conceive = conceiveService.checkOwner(userId, conceiveId);
        try {
            conceive.setAiResultJson(objectMapper.writeValueAsString(aiResult));
        } catch (JsonProcessingException e) {
            throw new BusinessException("同步失败：JSON格式错误");
        }
        conceive.setUpdateVersion((conceive.getUpdateVersion() == null ? 1 : conceive.getUpdateVersion()) + 1);
        conceiveMapper.updateById(conceive);

        AiChatRecord record = new AiChatRecord();
        record.setConceiveId(conceiveId);
        record.setUserMsg("[SYNC]");
        record.setAiReply("用户确认并同步微调内容");
        record.setChatType("SYNC");
        aiChatRecordMapper.insert(record);
    }
}
