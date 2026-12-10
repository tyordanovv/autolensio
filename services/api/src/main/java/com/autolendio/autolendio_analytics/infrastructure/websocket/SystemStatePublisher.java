package com.autolendio.autolendio_analytics.infrastructure.websocket;

import com.autolendio.autolendio_analytics.application.dto.system.SystemStateDto;
import com.autolendio.autolendio_analytics.application.service.system.SystemStateService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class SystemStatePublisher {

    private final SimpMessagingTemplate messagingTemplate;
    private final SystemStateService systemStateService;

    public SystemStatePublisher(
            SimpMessagingTemplate messagingTemplate,
            SystemStateService systemStateService
    ) {
        this.messagingTemplate = messagingTemplate;
        this.systemStateService = systemStateService;
    }

    @Scheduled(fixedDelay = 5000)
    public void publish() {
        SystemStateDto state = systemStateService.getCurrentState();

        messagingTemplate.convertAndSend("/topic/system-state", state);

        log.debug("Published system state to /topic/system-state - scraper healthy={}, lastRunSuccess={}, manualRun={}",
                state.scraper().healthy(), state.scraper().lastRun().success(), state.manualRun().status());
    }
}