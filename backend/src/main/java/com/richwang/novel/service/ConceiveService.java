package com.richwang.novel.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.richwang.novel.common.BusinessException;
import com.richwang.novel.dto.conceive.ConceiveDetailVO;
import com.richwang.novel.dto.conceive.ConceiveGenerateRequest;
import com.richwang.novel.dto.conceive.ConceiveHistoryItemVO;
import com.richwang.novel.entity.NovelConceive;
import com.richwang.novel.mapper.NovelConceiveMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 构思服务：负责一键生成、保存、历史查询、详情查询与权限校验。
 */
@Service
@RequiredArgsConstructor
public class ConceiveService {

    private final NovelConceiveMapper conceiveMapper;
    private final KimClientService kimClientService;
    private final RedisSupportService redisSupportService;
    private final ObjectMapper objectMapper;

    /**
     * 一键生成构思：限流 -> 组装 Prompt -> 调用 Kimi -> 落库。
     */
    public Map<String, Object> generate(Long userId, ConceiveGenerateRequest request, int maxDailyCalls) {
        long count = redisSupportService.increaseDailyCount("kim:daily", userId);
        if (count > maxDailyCalls) {
            throw new BusinessException(429, "今日Kimi调用次数已达上限");
        }

        String prompt = """
                你是小说策划助手。请根据输入生成小说构思，必须严格返回JSON对象，字段包含：
                assistantReply, outline(array), world(string), characters(array{name,goal}), relations(array{source,target,label}), map(array{region,feature}), inspirations(array)
                输入：题材=%s；梗概=%s；风格=%s；结局=%s
                """.formatted(request.getTheme(), request.getContent(), request.getStyle(), request.getEndingType());

        String aiJson = kimClientService.chat(List.of(
                new KimClientService.ChatMessage("system", "你必须返回严格JSON，禁止额外解释。"),
                new KimClientService.ChatMessage("user", prompt)
        ), 0.7, true);

        NovelConceive conceive = new NovelConceive();
        conceive.setUserId(userId);
        conceive.setTheme(request.getTheme());
        conceive.setContent(request.getContent());
        conceive.setStyle(request.getStyle());
        conceive.setEndingType(request.getEndingType());
        conceive.setAiResultJson(aiJson);
        conceive.setUpdateVersion(1);
        conceiveMapper.insert(conceive);

        redisSupportService.saveContext("kim:chat:ctx:" + conceive.getId(), new ArrayList<>(), Duration.ofHours(2));

        Map<String, Object> data = new HashMap<>();
        data.put("conceiveId", conceive.getId());
        data.put("aiResult", parseOrRaw(aiJson));
        return data;
    }

    /**
     * 手动保存用户编辑后的构思 JSON。
     */
    public void saveResult(Long userId, Long id, Object aiResult) {
        NovelConceive conceive = checkOwner(userId, id);
        try {
            conceive.setAiResultJson(objectMapper.writeValueAsString(aiResult));
        } catch (JsonProcessingException e) {
            throw new BusinessException("保存失败：JSON格式错误");
        }
        conceiveMapper.updateById(conceive);
    }

    public List<ConceiveHistoryItemVO> history(Long userId) {
        List<NovelConceive> list = conceiveMapper.selectList(
                new LambdaQueryWrapper<NovelConceive>()
                        .eq(NovelConceive::getUserId, userId)
                        .orderByDesc(NovelConceive::getUpdateTime));
        List<ConceiveHistoryItemVO> result = new ArrayList<>();
        for (NovelConceive c : list) {
            ConceiveHistoryItemVO vo = new ConceiveHistoryItemVO();
            vo.setId(c.getId());
            vo.setTheme(c.getTheme());
            vo.setStyle(c.getStyle());
            vo.setEndingType(c.getEndingType());
            vo.setUpdateVersion(c.getUpdateVersion());
            vo.setUpdateTime(c.getUpdateTime());
            result.add(vo);
        }
        return result;
    }

    public ConceiveDetailVO detail(Long userId, Long id) {
        NovelConceive conceive = checkOwner(userId, id);
        ConceiveDetailVO vo = new ConceiveDetailVO();
        vo.setId(conceive.getId());
        vo.setTheme(conceive.getTheme());
        vo.setContent(conceive.getContent());
        vo.setStyle(conceive.getStyle());
        vo.setEndingType(conceive.getEndingType());
        vo.setAiResultJson(conceive.getAiResultJson());
        vo.setUpdateVersion(conceive.getUpdateVersion());
        return vo;
    }

    /**
     * 核心安全校验：检查构思是否存在且属于当前用户。
     */
    public NovelConceive checkOwner(Long userId, Long conceiveId) {
        NovelConceive conceive = conceiveMapper.selectById(conceiveId);
        if (conceive == null) {
            throw new BusinessException(404, "构思不存在");
        }
        if (!conceive.getUserId().equals(userId)) {
            throw new BusinessException(403, "无权限访问该构思");
        }
        return conceive;
    }

    public Object parseOrRaw(String json) {
        try {
            return objectMapper.readValue(json, Object.class);
        } catch (Exception e) {
            return Map.of("raw", json);
        }
    }
}
