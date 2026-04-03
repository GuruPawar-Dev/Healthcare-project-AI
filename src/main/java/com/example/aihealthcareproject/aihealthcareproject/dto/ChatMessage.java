package com.example.aihealthcareproject.aihealthcareproject.dto;

import java.time.LocalDateTime;

/**
 * DTO representing a single message in chat history
 */
public class ChatMessage {
    
    private String sessionId;
    private String role; // "user" or "assistant"
    private String content;
    private LocalDateTime timestamp;
    private String workflowId;
    
    public ChatMessage() {
        this.timestamp = LocalDateTime.now();
    }
    
    public ChatMessage(String sessionId, String role, String content, String workflowId) {
        this.sessionId = sessionId;
        this.role = role;
        this.content = content;
        this.workflowId = workflowId;
        this.timestamp = LocalDateTime.now();
    }
    
    public String getSessionId() {
        return sessionId;
    }
    
    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }
    
    public String getRole() {
        return role;
    }
    
    public void setRole(String role) {
        this.role = role;
    }
    
    public String getContent() {
        return content;
    }
    
    public void setContent(String content) {
        this.content = content;
    }
    
    public LocalDateTime getTimestamp() {
        return timestamp;
    }
    
    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }
    
    public String getWorkflowId() {
        return workflowId;
    }
    
    public void setWorkflowId(String workflowId) {
        this.workflowId = workflowId;
    }
}
