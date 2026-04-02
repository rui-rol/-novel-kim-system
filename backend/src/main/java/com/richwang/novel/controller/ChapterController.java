package com.richwang.novel.controller;

import com.richwang.novel.common.ApiResponse;
import com.richwang.novel.dto.chapter.ChapterSaveRequest;
import com.richwang.novel.entity.NovelChapter;
import com.richwang.novel.service.ChapterService;
import com.richwang.novel.util.SecurityUtil;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 章节接口：保存章节、查询章节列表。
 */
@RestController
@RequestMapping("/api/chapter")
@RequiredArgsConstructor
public class ChapterController {

    private final ChapterService chapterService;

    @PostMapping("/save")
    public ApiResponse<NovelChapter> save(@Valid @RequestBody ChapterSaveRequest request) {
        return ApiResponse.ok(chapterService.save(SecurityUtil.currentUserId(), request));
    }

    @GetMapping("/list/{cid}")
    public ApiResponse<List<NovelChapter>> list(@PathVariable("cid") Long conceiveId) {
        return ApiResponse.ok(chapterService.list(SecurityUtil.currentUserId(), conceiveId));
    }
}
