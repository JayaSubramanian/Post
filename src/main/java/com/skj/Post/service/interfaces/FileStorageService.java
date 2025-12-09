package com.skj.Post.service.interfaces;

import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

public interface FileStorageService {

    String uploadFile(MultipartFile file, String folderName) throws IOException;

    void deleteFile(String fileKey) throws IOException;

    String getFileUrl(String fileKey);
}
