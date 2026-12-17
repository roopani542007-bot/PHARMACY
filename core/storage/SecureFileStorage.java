package com.pharmacy.core.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.pharmacy.core.exception.BusinessException;

/**
 * Saves uploaded documents (invoices) safely: only JPG, PNG or PDF (checked from the file
 * CONTENT), maximum 5 MB, random file name, stored outside the public web folders.
 */
@Service
public class SecureFileStorage {

    private static final long MAX_BYTES = 5L * 1024 * 1024;

    private final Path base;

    public SecureFileStorage(@Value("${app.upload-dir:uploads}") String uploadDir) {
        this.base = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    public record Stored(String storedName, String contentType, long size) { }

    public Stored store(MultipartFile file, String folder) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("Please choose a file to upload.");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new BusinessException("The file is too large. The maximum size is 5 MB.");
        }
        byte[] data;
        try {
            data = file.getBytes();
        } catch (IOException e) {
            throw new BusinessException("The file could not be read. Please try again.");
        }
        String contentType = detectType(data);
        if (contentType == null) {
            throw new BusinessException("Only JPG, PNG or PDF files are allowed.");
        }
        String extension = switch (contentType) {
            case "image/jpeg" -> "jpg";
            case "image/png" -> "png";
            default -> "pdf";
        };
        String storedName = UUID.randomUUID() + "." + extension;
        try {
            Path dir = base.resolve(folder).normalize();
            Files.createDirectories(dir);
            Files.write(dir.resolve(storedName), data);
        } catch (IOException e) {
            throw new BusinessException("The file could not be saved. Please try again.");
        }
        return new Stored(storedName, contentType, data.length);
    }

    public Resource load(String folder, String storedName) {
        Path dir = base.resolve(folder).normalize();
        Path path = dir.resolve(storedName).normalize();
        if (!path.startsWith(dir) || !Files.exists(path)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "File not found");
        }
        return new FileSystemResource(path);
    }

    private String detectType(byte[] d) {
        if (d.length >= 3 && (d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8 && (d[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (d.length >= 4 && (d[0] & 0xFF) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G') {
            return "image/png";
        }
        if (d.length >= 4 && d[0] == '%' && d[1] == 'P' && d[2] == 'D' && d[3] == 'F') {
            return "application/pdf";
        }
        return null;
    }
}
