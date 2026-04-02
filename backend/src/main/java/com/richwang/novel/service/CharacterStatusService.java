package com.richwang.novel.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.richwang.novel.entity.NovelCharacterStatus;
import com.richwang.novel.mapper.NovelCharacterStatusMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CharacterStatusService {

    private final ConceiveService conceiveService;
    private final NovelCharacterStatusMapper statusMapper;

    public List<NovelCharacterStatus> list(Long userId, Long conceiveId) {
        conceiveService.checkOwner(userId, conceiveId);
        return statusMapper.selectList(new LambdaQueryWrapper<NovelCharacterStatus>()
                .eq(NovelCharacterStatus::getConceiveId, conceiveId)
                .orderByDesc(NovelCharacterStatus::getUpdateTime));
    }
}
