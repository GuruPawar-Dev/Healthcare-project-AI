package com.example.aihealthcareproject.aihealthcareproject.dto;

import java.util.Map;

/**
 * DTO for chat request payload
 */
public class ChatRequest {
    
    private String message;
    private String sessionId;
    private Map<String, String> metadata; // For dynamic filters
    
    public ChatRequest() {
    }
    
    public ChatRequest(String message, String sessionId) {
        this.message = message;
        this.sessionId = sessionId;
    }
    
    public String getMessage() {
        return message;
    }
    
    public void setMessage(String message) {
        this.message = message;
    }
    
    public String getSessionId() {
        return sessionId;
    }
    
    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }
    
    public Map<String, String> getMetadata() {
        return metadata;
    }
    
    public void setMetadata(Map<String, String> metadata) {
        this.metadata = metadata;
    }
}
