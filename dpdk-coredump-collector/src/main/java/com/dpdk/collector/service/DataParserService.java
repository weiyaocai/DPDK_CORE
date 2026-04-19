package com.dpdk.collector.service;

import com.dpdk.collector.entity.CoredumpFile;
import com.dpdk.collector.entity.LogFile;
import com.dpdk.collector.entity.ParsedFeature;
import com.dpdk.collector.repository.CoredumpFileRepository;
import com.dpdk.collector.repository.LogFileRepository;
import com.dpdk.collector.repository.ParsedFeatureRepository;
import com.dpdk.collector.util.DpdkLogParserUtil;
import com.dpdk.collector.util.GdbParserUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.File;

@Service
@RequiredArgsConstructor
public class DataParserService {
    private final CoredumpFileRepository coredumpFileRepository;
    private final LogFileRepository logFileRepository;
    private final ParsedFeatureRepository parsedFeatureRepository;
    private final DataNormalizationService normalizationService;
    
    @Async
    public void parseCoredumpFileAsync(CoredumpFile coredumpFile) {
        try {
            // 更新状态为解析中
            coredumpFile.setStatus("PARSING");
            coredumpFileRepository.save(coredumpFile);
            
            // 调用GDB解析Core文件
            File coreFile = new File(coredumpFile.getFilePath());
            GdbParserUtil.GdbParseResult result = GdbParserUtil.parseCoredump(coreFile);
            
            // 数据标准化处理
            ParsedFeature feature = normalizationService.normalizeCoredumpResult(result);
            feature.setFileId(coredumpFile.getId());
            feature.setFileType("COREDUMP");
            
            // 保存标准化特征
            parsedFeatureRepository.save(feature);
            
            // 更新状态为解析完成
            coredumpFile.setStatus("PARSED");
            coredumpFileRepository.save(coredumpFile);
            
        } catch (Exception e) {
            // 更新状态为解析失败
            coredumpFile.setStatus("FAILED");
            coredumpFile.setErrorMessage(e.getMessage());
            coredumpFileRepository.save(coredumpFile);
            e.printStackTrace();
        }
    }
    
    @Async
    public void parseLogFileAsync(LogFile logFile) {
        try {
            logFile.setStatus("PARSING");
            logFileRepository.save(logFile);
            
            // 解析DPDK日志文件
            File logFileObj = new File(logFile.getFilePath());
            DpdkLogParserUtil.LogParseResult result = DpdkLogParserUtil.parseLog(logFileObj);
            
            // 数据标准化处理
            ParsedFeature feature = normalizationService.normalizeLogResult(result);
            feature.setFileId(logFile.getId());
            feature.setFileType("LOG");
            
            parsedFeatureRepository.save(feature);
            
            logFile.setStatus("PARSED");
            logFileRepository.save(logFile);
            
        } catch (Exception e) {
            logFile.setStatus("FAILED");
            logFile.setErrorMessage(e.getMessage());
            logFileRepository.save(logFile);
            e.printStackTrace();
        }
    }
}