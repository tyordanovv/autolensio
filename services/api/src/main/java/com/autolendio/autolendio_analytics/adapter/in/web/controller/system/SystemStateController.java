package com.autolendio.autolendio_analytics.adapter.in.web.controller.system;

import com.autolendio.autolendio_analytics.application.dto.system.SystemStateDto;
import com.autolendio.autolendio_analytics.application.service.system.SystemStateService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/system")
public class SystemStateController {

    private final SystemStateService systemStateService;

    public SystemStateController(SystemStateService systemStateService) {
        this.systemStateService = systemStateService;
    }

    @GetMapping("/state")
    public SystemStateDto state() {
        return systemStateService.getCurrentState();
    }
}