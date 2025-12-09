package com.skj.Post.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class FileResponseDto {

    private Long id;
    private String fileName;
    private String fileType;
    private String fileUrl;
    private Long fileSize;
}
