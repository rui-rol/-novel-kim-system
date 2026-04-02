package com.richwang.novel.dto.chapter;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ChapterSaveRequest {
    private Long id;
    @NotNull
    private Long conceiveId;
    private String chapterTitle;
    private String chapterContent;
    private Integer sort;
}
