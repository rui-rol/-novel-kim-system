package com.richwang.novel.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.richwang.novel.dto.chapter.ChapterSaveRequest;
import com.richwang.novel.entity.NovelChapter;
import com.richwang.novel.mapper.NovelChapterMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ChapterService {

    private final ConceiveService conceiveService;
    private final NovelChapterMapper chapterMapper;

    public NovelChapter save(Long userId, ChapterSaveRequest request) {
        conceiveService.checkOwner(userId, request.getConceiveId());
        NovelChapter chapter = request.getId() == null ? new NovelChapter() : chapterMapper.selectById(request.getId());
        if (chapter == null) {
            chapter = new NovelChapter();
        }
        chapter.setConceiveId(request.getConceiveId());
        chapter.setChapterTitle(request.getChapterTitle());
        chapter.setChapterContent(request.getChapterContent());
        chapter.setSort(request.getSort() == null ? 0 : request.getSort());
        if (chapter.getId() == null) {
            chapterMapper.insert(chapter);
        } else {
            chapterMapper.updateById(chapter);
        }
        return chapter;
    }

    public List<NovelChapter> list(Long userId, Long conceiveId) {
        conceiveService.checkOwner(userId, conceiveId);
        return chapterMapper.selectList(new LambdaQueryWrapper<NovelChapter>()
                .eq(NovelChapter::getConceiveId, conceiveId)
                .orderByAsc(NovelChapter::getSort)
                .orderByAsc(NovelChapter::getId));
    }
}
