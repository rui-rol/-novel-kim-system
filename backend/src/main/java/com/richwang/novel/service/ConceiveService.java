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
import java.util.LinkedHashMap;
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

        // 兼容模型偶发返回字段不全/命名漂移，统一归一化后再入库。
        Object parsed = parseOrRaw(aiJson);
        Map<String, Object> normalized = normalizeGeneratedResult(parsed, request);

        NovelConceive conceive = new NovelConceive();
        conceive.setUserId(userId);
        conceive.setTheme(request.getTheme());
        conceive.setContent(request.getContent());
        conceive.setStyle(request.getStyle());
        conceive.setEndingType(request.getEndingType());
        try {
            conceive.setAiResultJson(objectMapper.writeValueAsString(normalized));
        } catch (JsonProcessingException e) {
            throw new BusinessException("生成结果序列化失败");
        }
        conceive.setUpdateVersion(1);
        conceiveMapper.insert(conceive);

        redisSupportService.saveContext("kim:chat:ctx:" + conceive.getId(), new ArrayList<>(), Duration.ofHours(2));

        Map<String, Object> data = new HashMap<>();
        data.put("conceiveId", conceive.getId());
        data.put("aiResult", normalized);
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

    /**
     * 归一化生成结果，确保前端必需字段始终可展示。
     */
    private Map<String, Object> normalizeGeneratedResult(Object parsed, ConceiveGenerateRequest request) {
        Map<String, Object> raw = parsed instanceof Map<?, ?> rawMap ? castMap(rawMap) : new HashMap<>();

        Map<String, Object> result = new LinkedHashMap<>();

        String assistantReply = firstNonBlank(
                asText(raw.get("assistantReply")),
                asText(raw.get("fieldReply")),
                asText(raw.get("reply"))
        );
        if (assistantReply.isBlank()) {
            assistantReply = "已生成初版构思，你可以继续在微调面板优化。";
        }
        result.put("assistantReply", assistantReply);

        List<String> outline = toStringList(raw.get("outline"));
        if (outline.isEmpty()) {
            outline = List.of(
                    "序章：" + request.getTheme() + "世界的异常征兆",
                    "第一幕：主角卷入核心冲突",
                    "第二幕：真相逐步揭露与关系重组",
                    "终幕：以" + request.getEndingType() + "收束主线"
            );
        }
        result.put("outline", outline);

        String world = asText(raw.get("world"));
        if (world.isBlank()) {
            world = "这是一个" + request.getTheme() + "题材的世界，整体风格为" + request.getStyle() + "。";
        }
        result.put("world", world);

        List<Map<String, Object>> characters = toObjectList(raw.get("characters"));
        if (characters.isEmpty()) {
            characters = List.of(
                    Map.of("name", "主角", "goal", "破解核心谜题并完成成长"),
                    Map.of("name", "关键搭档", "goal", "与主角共同推进主线"));
        }
        result.put("characters", characters);

        List<Map<String, Object>> relations = toObjectList(raw.get("relations"));
        if (relations.isEmpty()) {
            relations = List.of(Map.of("source", "主角", "target", "关键搭档", "label", "合作中伴随冲突"));
        }
        result.put("relations", relations);

        List<Map<String, Object>> mapList = toObjectList(raw.get("map"));
        if (mapList.isEmpty()) {
            mapList = List.of(
                    Map.of("region", "主舞台", "feature", "剧情核心冲突发生地"),
                    Map.of("region", "隐秘区域", "feature", "关键线索与反转来源"));
        }
        result.put("map", mapList);

        List<String> inspirations = toStringList(raw.get("inspirations"));
        if (inspirations.isEmpty()) {
            inspirations = List.of("角色弧光强化", "主线与支线交叉推进", "关键伏笔前置");
        }
        result.put("inspirations", inspirations);

        return result;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> castMap(Map<?, ?> source) {
        return (Map<String, Object>) source;
    }

    private String asText(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return "";
    }

    private List<String> toStringList(Object value) {
        if (!(value instanceof List<?> list)) {
            return new ArrayList<>();
        }
        List<String> out = new ArrayList<>();
        for (Object item : list) {
            String text = asText(item);
            if (!text.isBlank()) {
                out.add(text);
            }
        }
        return out;
    }

    private List<Map<String, Object>> toObjectList(Object value) {
        if (!(value instanceof List<?> list)) {
            return new ArrayList<>();
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof Map<?, ?> map) {
                out.add(castMap(map));
            }
        }
        return out;
    }

    public Object parseOrRaw(String json) {
        try {
            return objectMapper.readValue(json, Object.class);
        } catch (Exception e) {
            return Map.of("raw", json);
        }
    }
}
