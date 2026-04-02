package com.richwang.novel.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("novel_chapter")
public class NovelChapter {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long conceiveId;
    private String chapterTitle;
    private String chapterContent;
    private Integer sort;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
