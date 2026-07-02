package com.apimonitor.dashboard.controller;

import com.apimonitor.dashboard.dto.AlertDto;
import com.apimonitor.dashboard.dto.PagedResponseDto;
import com.apimonitor.dashboard.service.AlertQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/alerts")
@RequiredArgsConstructor
public class AlertController {

    private final AlertQueryService alertQueryService;

    @GetMapping
    public PagedResponseDto<AlertDto> getRecentAlerts(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var pageable = PageRequest.of(page, Math.min(size, 100), Sort.by("triggeredAt").descending());
        return PagedResponseDto.from(alertQueryService.getRecentAlerts(pageable));
    }
}
