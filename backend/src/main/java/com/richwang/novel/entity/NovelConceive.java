package com.richwang.novel.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("novel_conceive")
public class NovelConceive {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String theme;
    private String content;
    private String style;
    private String endingType;
    private String aiResultJson;
    private Integer updateVersion;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
