package com.example.aihealthcareproject.aihealthcareproject.dto;

import java.util.List;

/**
 * DTO for chat history response
 */
public class ChatHistoryResponse {
    
    private String sessionId;
    private List<ChatMessage> messages;
    private int totalMessages;
    
    public ChatHistoryResponse() {
    }
    
    public ChatHistoryResponse(String sessionId, List<ChatMessage> messages) {
        this.sessionId = sessionId;
        this.messages = messages;
        this.totalMessages = messages != null ? messages.size() : 0;
    }
    
    public String getSessionId() {
        return sessionId;
    }
    
    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }
    
    public List<ChatMessage> getMessages() {
        return messages;
    }
    
    public void setMessages(List<ChatMessage> messages) {
        this.messages = messages;
        this.totalMessages = messages != null ? messages.size() : 0;
    }
    
    public int getTotalMessages() {
        return totalMessages;
    }
    
    public void setTotalMessages(int totalMessages) {
        this.totalMessages = totalMessages;
    }
}
