package com.dpdk.collector.controller;

import com.dpdk.collector.entity.CoredumpFile;
import com.dpdk.collector.entity.LogFile;
import com.dpdk.collector.repository.CoredumpFileRepository;
import com.dpdk.collector.repository.LogFileRepository;
import com.dpdk.collector.service.DataParserService;
import com.dpdk.collector.service.FileStorageService;
import com.dpdk.collector.util.FileHashUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Map;

@RestController
@RequestMapping("/api/collect")
@RequiredArgsConstructor
public class DataCollectionController {
    private final FileStorageService fileStorageService;
    private final CoredumpFileRepository coredumpFileRepository;
    private final LogFileRepository logFileRepository;
    private final DataParserService dataParserService;
    
@PostMapping("/coredump")
    public ResponseEntity<?> uploadCoredump(@RequestParam("file") MultipartFile file) {
        File tempFile = null;
        try {
            tempFile = File.createTempFile("temp", ".core");
            file.transferTo(tempFile);
            String fileHash = FileHashUtil.calculateMD5(tempFile);

            if (coredumpFileRepository.existsByFileHash(fileHash)) {
                return ResponseEntity.badRequest().body(Map.of("error", "该Core文件已存在"));
            }

            String storedPath = fileStorageService.storeUploadedFile(tempFile, "coredumps");
            tempFile.delete();
            tempFile = null;

            CoredumpFile coredumpFile = CoredumpFile.builder()
                    .fileName(file.getOriginalFilename())
                    .filePath(storedPath)
                    .fileSize(new File(storedPath).length())
                    .fileHash(fileHash)
                    .generateTime(LocalDateTime.now())
                    .uploadTime(LocalDateTime.now())
                    .sourceType("UPLOAD")
                    .status("PENDING")
                    .build();

            coredumpFile = coredumpFileRepository.save(coredumpFile);

            dataParserService.parseCoredumpFileAsync(coredumpFile);

            return ResponseEntity.ok(coredumpFile);

        } catch (Exception e) {
            if (tempFile != null) {
                tempFile.delete();
            }
            return ResponseEntity.internalServerError().body(Map.of("error", "上传失败: " + e.getMessage()));
        }
    }

    @PostMapping("/log")
    public ResponseEntity<?> uploadLog(@RequestParam("file") MultipartFile file) {
        File tempFile = null;
        try {
            tempFile = File.createTempFile("temp", ".log");
            file.transferTo(tempFile);
            String fileHash = FileHashUtil.calculateMD5(tempFile);

            if (logFileRepository.existsByFileHash(fileHash)) {
                return ResponseEntity.badRequest().body(Map.of("error", "该日志文件已存在"));
            }

            String storedPath = fileStorageService.storeUploadedFile(tempFile, "logs");
            tempFile.delete();
            tempFile = null;

            LogFile logFile = LogFile.builder()
                    .fileName(file.getOriginalFilename())
                    .filePath(storedPath)
                    .fileSize(new File(storedPath).length())
                    .fileHash(fileHash)
                    .generateTime(LocalDateTime.now())
                    .uploadTime(LocalDateTime.now())
                    .sourceType("UPLOAD")
                    .status("PENDING")
                    .build();

            logFile = logFileRepository.save(logFile);

            dataParserService.parseLogFileAsync(logFile);

            return ResponseEntity.ok(logFile);

        } catch (Exception e) {
            if (tempFile != null) {
                tempFile.delete();
            }
            return ResponseEntity.internalServerError().body(Map.of("error", "上传失败: " + e.getMessage()));
        }
    }

    @DeleteMapping("/coredump/{id}")
    @Transactional
    public ResponseEntity<?> deleteCoredump(@org.springframework.web.bind.annotation.PathVariable Long id) {
        return coredumpFileRepository.findById(id)
                .map(file -> {
                    fileStorageService.deleteFile(file.getFilePath());
                    coredumpFileRepository.delete(file);
                    coredumpFileRepository.flush();
                    return ResponseEntity.ok().build();
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/log/{id}")
    @Transactional
    public ResponseEntity<?> deleteLog(@org.springframework.web.bind.annotation.PathVariable Long id) {
        return logFileRepository.findById(id)
                .map(file -> {
                    fileStorageService.deleteFile(file.getFilePath());
                    logFileRepository.delete(file);
                    logFileRepository.flush();
                    return ResponseEntity.ok().build();
                })
                .orElse(ResponseEntity.notFound().build());
    }
}