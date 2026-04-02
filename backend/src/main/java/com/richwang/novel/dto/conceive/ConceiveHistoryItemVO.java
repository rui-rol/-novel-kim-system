package com.richwang.novel.dto.conceive;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ConceiveHistoryItemVO {
    private Long id;
    private String theme;
    private String style;
    private String endingType;
    private Integer updateVersion;
    private LocalDateTime updateTime;
}
