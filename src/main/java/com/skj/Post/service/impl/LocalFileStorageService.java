package com.skj.Post.service.impl;

import com.skj.Post.service.interfaces.FileStorageService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

@Service
@Slf4j
public class LocalFileStorageService implements FileStorageService {

    @Value("${file.upload-dir:uploads}")
    private String uploadDir;

    @Value("${server.url:http://localhost:8080}")
    private String serverUrl;

    @Override
    public String uploadFile(MultipartFile file, String folderName) throws IOException {
        String originalFileName = file.getOriginalFilename();
        String fileExtension = "";

        if (originalFileName != null && originalFileName.contains(".")) {
            fileExtension = originalFileName.substring(originalFileName.lastIndexOf("."));
        }

        String uniqueFileName = UUID.randomUUID().toString() + fileExtension;
        Path uploadPath = Paths.get(uploadDir, folderName);

        // Create directory if it doesn't exist
        if (!Files.exists(uploadPath)) {
            Files.createDirectories(uploadPath);
        }

        Path filePath = uploadPath.resolve(uniqueFileName);
        Files.copy(file.getInputStream(), filePath);

        log.info("File saved locally: {}", filePath);
        return folderName + "/" + uniqueFileName;
    }

    @Override
    public void deleteFile(String fileKey) throws IOException {
        Path filePath = Paths.get(uploadDir, fileKey);
        if (Files.exists(filePath)) {
            Files.delete(filePath);
            log.info("File deleted successfully: {}", fileKey);
        } else {
            log.warn("File not found: {}", fileKey);
        }
    }

    @Override
    public String getFileUrl(String fileKey) {
        return serverUrl + "/api/files/" + fileKey;
    }
}
