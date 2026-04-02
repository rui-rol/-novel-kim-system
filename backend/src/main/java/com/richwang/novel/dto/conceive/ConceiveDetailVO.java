package com.richwang.novel.dto.conceive;

import lombok.Data;

@Data
public class ConceiveDetailVO {
    private Long id;
    private String theme;
    private String content;
    private String style;
    private String endingType;
    private String aiResultJson;
    private Integer updateVersion;
}
