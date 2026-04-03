package com.example.aihealthcareproject.aihealthcareproject.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * DTO for chat response payload
 */
public class ChatResponse {
    
    private String workflowId;
    private String response;
    private List<String> citations;
    private String disclaimer;
    private LocalDateTime timestamp;
    private boolean escalationRequired;
    private String escalationReason;
    
    public ChatResponse() {
        this.timestamp = LocalDateTime.now();
    }
    
    public ChatResponse(String workflowId, String response) {
        this.workflowId = workflowId;
        this.response = response;
        this.timestamp = LocalDateTime.now();
    }
    
    public String getWorkflowId() {
        return workflowId;
    }
    
    public void setWorkflowId(String workflowId) {
        this.workflowId = workflowId;
    }
    
    public String getResponse() {
        return response;
    }
    
    public void setResponse(String response) {
        this.response = response;
    }
    
    public List<String> getCitations() {
        return citations;
    }
    
    public void setCitations(List<String> citations) {
        this.citations = citations;
    }
    
    public String getDisclaimer() {
        return disclaimer;
    }
    
    public void setDisclaimer(String disclaimer) {
        this.disclaimer = disclaimer;
    }
    
    public LocalDateTime getTimestamp() {
        return timestamp;
    }
    
    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }
    
    public boolean isEscalationRequired() {
        return escalationRequired;
    }
    
    public void setEscalationRequired(boolean escalationRequired) {
        this.escalationRequired = escalationRequired;
    }
    
    public String getEscalationReason() {
        return escalationReason;
    }
    
    public void setEscalationReason(String escalationReason) {
        this.escalationReason = escalationReason;
    }
}
