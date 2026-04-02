package com.richwang.novel.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("novel_character_status")
public class NovelCharacterStatus {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long conceiveId;
    private String characterName;
    private String mood;
    private Integer favorability;
    private String situation;
    private String ability;
    private String secretStatus;
    private LocalDateTime updateTime;
}
