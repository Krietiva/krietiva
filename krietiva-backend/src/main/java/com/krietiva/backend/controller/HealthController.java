package com.krietiva.backend.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.HashMap;
import java.util.Map;

@RestController
public class HealthController {

    @GetMapping("/")
    public Map<String, Object> root() {
        Map<String, Object> response = new HashMap<>();
        response.put("status", "online");
        response.put("service", "Krietiva Backend");
        response.put("version", "1.0.0");
        response.put("websocket", "ws://localhost:8080/ws");
        return response;
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        Map<String, Object> response = new HashMap<>();
        response.put("status", "UP");
        response.put("websocket", "enabled");
        response.put("timestamp", System.currentTimeMillis());
        return response;
    }

    @GetMapping("/ws-info")
    public Map<String, Object> wsInfo() {
        Map<String, Object> response = new HashMap<>();
        response.put("endpoint", "/ws");
        response.put("protocol", "STOMP over WebSocket");
        response.put("sockjs", "enabled");
        
        Map<String, String> destinations = new HashMap<>();
        destinations.put("public_chat", "/topic/chat");
        destinations.put("private_message", "/queue/private");
        destinations.put("send_public", "/app/chat.send");
        destinations.put("send_private", "/app/chat.private");
        
        response.put("destinations", destinations);
        return response;
    }
}
