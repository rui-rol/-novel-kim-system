package com.richwang.novel.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.richwang.novel.common.BusinessException;
import com.richwang.novel.dto.conceive.ConceiveDetailVO;
import com.richwang.novel.dto.conceive.ConceiveGenerateRequest;
import com.richwang.novel.dto.conceive.ConceiveHistoryItemVO;
import com.richwang.novel.entity.AiChatRecord;
import com.richwang.novel.entity.NovelChapter;
import com.richwang.novel.entity.NovelCharacterStatus;
import com.richwang.novel.entity.NovelConceive;
import com.richwang.novel.mapper.AiChatRecordMapper;
import com.richwang.novel.mapper.NovelChapterMapper;
import com.richwang.novel.mapper.NovelCharacterStatusMapper;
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
    private final NovelChapterMapper chapterMapper;
    private final NovelCharacterStatusMapper characterStatusMapper;
    private final AiChatRecordMapper aiChatRecordMapper;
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
                assistantReply,
                coreHook(string),
                coreConflict(string),
                outline(array),
                world(string),
                mainLine(array{phase,goal,obstacle,payoff}),
                characters(array{name,goal}),
                factions(array{name,stance,goal}),
                relations(array{source,target,label}),
                foreshadows(array{setup,payoff,timing}),
                map(array{id,name,x,y,type,faction,danger,terrain,climate,description,links,rivers,roads}),
                inspirations(array)

                map字段约束：
                - x范围建议 80~920，y范围建议 80~460（用于前端可视化坐标）
                - links 为当前节点连接的其他节点 id 数组
                - type 参考值：capital/city/fortress/wild/ruin/port/sect/secret
                - terrain 参考值：plain/mountain/forest/desert/swamp/lake/volcano/ocean
                - climate 参考值：temperate/tropical/arid/polar/subtropical
                - rivers/roads 格式为数组，每项为 {targetId, label}，label 如"长江"、"御道"

                mainLine 要求体现三幕推进；foreshadows 至少给 3 组伏笔。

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

    public void delete(Long userId, Long id) {
        NovelConceive conceive = checkOwner(userId, id);
        chapterMapper.delete(new LambdaQueryWrapper<NovelChapter>().eq(NovelChapter::getConceiveId, id));
        characterStatusMapper.delete(new LambdaQueryWrapper<NovelCharacterStatus>().eq(NovelCharacterStatus::getConceiveId, id));
        aiChatRecordMapper.delete(new LambdaQueryWrapper<AiChatRecord>().eq(AiChatRecord::getConceiveId, id));
        conceiveMapper.deleteById(conceive.getId());
        redisSupportService.deleteKey("kim:chat:ctx:" + id);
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

        String coreHook = asText(raw.get("coreHook"));
        if (coreHook.isBlank()) {
            coreHook = request.getTheme() + "题材下，主角被迫直面一场无法回避的命运选择。";
        }
        result.put("coreHook", coreHook);

        String coreConflict = asText(raw.get("coreConflict"));
        if (coreConflict.isBlank()) {
            coreConflict = "个人诉求与时代秩序发生正面冲突，且代价随推进不断升级。";
        }
        result.put("coreConflict", coreConflict);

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

        List<Map<String, Object>> mainLine = toObjectList(raw.get("mainLine"));
        if (mainLine.isEmpty()) {
            mainLine = List.of(
                    Map.of("phase", "第一幕", "goal", "建立主角动机与任务", "obstacle", "认知盲区与外部压制", "payoff", "主角被迫踏入主线战场"),
                    Map.of("phase", "第二幕", "goal", "揭示真相碎片并升级冲突", "obstacle", "盟友立场摇摆与资源不足", "payoff", "主角做出高代价抉择"),
                    Map.of("phase", "第三幕", "goal", "完成终局对抗并兑现主题", "obstacle", "反派底牌与内心创伤", "payoff", request.getEndingType() + "的终局收束")
            );
        }
        result.put("mainLine", mainLine);

        List<Map<String, Object>> characters = toObjectList(raw.get("characters"));
        if (characters.isEmpty()) {
            characters = List.of(
                    Map.of("name", "主角", "goal", "破解核心谜题并完成成长"),
                    Map.of("name", "关键搭档", "goal", "与主角共同推进主线"));
        }
        result.put("characters", characters);

        List<Map<String, Object>> factions = toObjectList(raw.get("factions"));
        if (factions.isEmpty()) {
            factions = List.of(
                    Map.of("name", "守序同盟", "stance", "维持现有秩序", "goal", "阻止世界失控"),
                    Map.of("name", "革新阵营", "stance", "打破旧规则", "goal", "夺取关键资源并重塑秩序")
            );
        }
        result.put("factions", factions);

        List<Map<String, Object>> relations = toObjectList(raw.get("relations"));
        if (relations.isEmpty()) {
            relations = List.of(Map.of("source", "主角", "target", "关键搭档", "label", "合作中伴随冲突"));
        }
        result.put("relations", relations);

        List<Map<String, Object>> foreshadows = toObjectList(raw.get("foreshadows"));
        if (foreshadows.isEmpty()) {
            foreshadows = List.of(
                    Map.of("setup", "主角身上的旧伤在特定频率下会发热", "payoff", "旧伤实为定位信标", "timing", "中段反转"),
                    Map.of("setup", "反派多次强调“秩序高于真相”", "payoff", "反派真实动机并非权力而是止损", "timing", "终局前"),
                    Map.of("setup", "配角随身携带看似无用的破损地图", "payoff", "地图揭示最终入口", "timing", "终章")
            );
        }
        result.put("foreshadows", foreshadows);

        List<Map<String, Object>> mapList = normalizeMapNodes(toObjectList(raw.get("map")));
        if (mapList.isEmpty()) {
            Map<String, Object> node1 = new LinkedHashMap<>();
            node1.put("id", "capital"); node1.put("name", "主城"); node1.put("x", 500); node1.put("y", 220);
            node1.put("type", "capital"); node1.put("faction", "中立"); node1.put("danger", "中");
            node1.put("terrain", "plain"); node1.put("climate", "temperate");
            node1.put("description", "剧情核心冲突发生地"); node1.put("links", List.of("frontier", "ruin"));

            Map<String, Object> node2 = new LinkedHashMap<>();
            node2.put("id", "frontier"); node2.put("name", "边境要塞"); node2.put("x", 260); node2.put("y", 340);
            node2.put("type", "fortress"); node2.put("faction", "守备军"); node2.put("danger", "高");
            node2.put("terrain", "mountain"); node2.put("climate", "temperate");
            node2.put("description", "主角首次卷入冲突的前线区域"); node2.put("links", List.of("capital"));

            Map<String, Object> node3 = new LinkedHashMap<>();
            node3.put("id", "ruin"); node3.put("name", "遗迹禁区"); node3.put("x", 760); node3.put("y", 170);
            node3.put("type", "ruin"); node3.put("faction", "未知"); node3.put("danger", "高");
            node3.put("terrain", "forest"); node3.put("climate", "tropical");
            node3.put("description", "关键线索与反转来源"); node3.put("links", List.of("capital"));

            mapList = List.of(node1, node2, node3);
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

    /**
     * 归一化地图节点，兼容老字段（region/feature）与新字段（name/description/x/y/links）。
     */
    private List<Map<String, Object>> normalizeMapNodes(List<Map<String, Object>> source) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (int i = 0; i < source.size(); i++) {
            Map<String, Object> item = source.get(i);
            String id = firstNonBlank(asText(item.get("id")), "node-" + (i + 1));
            String name = firstNonBlank(asText(item.get("name")), asText(item.get("region")), "区域" + (i + 1));
            String description = firstNonBlank(asText(item.get("description")), asText(item.get("feature")), "暂无描述");

            int x = parseIntOrDefault(item.get("x"), 140 + (i % 5) * 180);
            int y = parseIntOrDefault(item.get("y"), 110 + (i / 5) * 130);
            x = Math.max(80, Math.min(920, x));
            y = Math.max(80, Math.min(460, y));

            int level = parseIntOrDefault(item.get("level"), 2);
            level = Math.max(1, Math.min(5, level));

            String type = firstNonBlank(asText(item.get("type")), "city");
            String faction = firstNonBlank(asText(item.get("faction")), "中立");
            String danger = firstNonBlank(asText(item.get("danger")), "中");
            String terrain = firstNonBlank(asText(item.get("terrain")), "plain");
            String climate = firstNonBlank(asText(item.get("climate")), "temperate");

            List<String> links = toStringList(item.get("links"));
            if (links.isEmpty()) {
                links = toStringList(item.get("connections"));
            }

            // 归一化河流/道路
            List<Map<String, Object>> rivers = toObjectList(item.get("rivers"));
            List<Map<String, Object>> roads = toObjectList(item.get("roads"));

            Map<String, Object> normalized = new LinkedHashMap<>();
            normalized.put("id", id);
            normalized.put("name", name);
            normalized.put("x", x);
            normalized.put("y", y);
            normalized.put("type", type);
            normalized.put("faction", faction);
            normalized.put("danger", danger);
            normalized.put("level", level);
            normalized.put("terrain", terrain);
            normalized.put("climate", climate);
            normalized.put("description", description);
            normalized.put("links", links);
            normalized.put("rivers", rivers);
            normalized.put("roads", roads);
            result.add(normalized);
        }
        return result;
    }

    private int parseIntOrDefault(Object value, int defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(String.valueOf(value));
        } catch (Exception ignored) {
            return defaultValue;
        }
    }

    public Object parseOrRaw(String json) {
        try {
            return objectMapper.readValue(json, Object.class);
        } catch (Exception e) {
            return Map.of("raw", json);
        }
    }
}
