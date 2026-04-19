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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.time.LocalDateTime;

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
        try {
            // 计算文件哈希，防止重复上传
            File tempFile = File.createTempFile("temp", ".core");
            file.transferTo(tempFile);
            String fileHash = FileHashUtil.calculateMD5(tempFile);
            
            if (coredumpFileRepository.existsByFileHash(fileHash)) {
                return ResponseEntity.badRequest().body("该Core文件已存在");
            }
            
            // 存储文件
            String storedPath = fileStorageService.storeCoredumpFile(file);
            
            // 保存文件信息
            CoredumpFile coredumpFile = CoredumpFile.builder()
                    .fileName(file.getOriginalFilename())
                    .filePath(storedPath)
                    .fileSize(file.getSize())
                    .fileHash(fileHash)
                    .generateTime(LocalDateTime.now())
                    .uploadTime(LocalDateTime.now())
                    .sourceType("MANUAL_UPLOAD")
                    .status("PENDING")
                    .build();
            
            coredumpFile = coredumpFileRepository.save(coredumpFile);
            
            // 异步解析
            dataParserService.parseCoredumpFileAsync(coredumpFile);
            
            return ResponseEntity.ok(coredumpFile);
            
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body("上传失败: " + e.getMessage());
        }
    }
    
    @PostMapping("/log")
    public ResponseEntity<?> uploadLog(@RequestParam("file") MultipartFile file) {
        try {
            File tempFile = File.createTempFile("temp", ".log");
            file.transferTo(tempFile);
            String fileHash = FileHashUtil.calculateMD5(tempFile);
            
            if (logFileRepository.existsByFileHash(fileHash)) {
                return ResponseEntity.badRequest().body("该日志文件已存在");
            }
            
            String storedPath = fileStorageService.storeLogFile(file);
            
            LogFile logFile = LogFile.builder()
                    .fileName(file.getOriginalFilename())
                    .filePath(storedPath)
                    .fileSize(file.getSize())
                    .fileHash(fileHash)
                    .generateTime(LocalDateTime.now())
                    .uploadTime(LocalDateTime.now())
                    .sourceType("MANUAL_UPLOAD")
                    .status("PENDING")
                    .build();
            
            logFile = logFileRepository.save(logFile);
            
            dataParserService.parseLogFileAsync(logFile);
            
            return ResponseEntity.ok(logFile);
            
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body("上传失败: " + e.getMessage());
        }
    }
}