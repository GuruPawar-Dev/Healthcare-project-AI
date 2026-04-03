package com.example.aihealthcareproject.aihealthcareproject.dto;

/**
 * DTO for document ingestion response
 */
public class IngestionResponse {
    
    private String message;
    private int totalDocuments;
    private int chunksCreated;
    private boolean success;
    
    public IngestionResponse() {
    }
    
    public IngestionResponse(String message, int totalDocuments, int chunksCreated, boolean success) {
        this.message = message;
        this.totalDocuments = totalDocuments;
        this.chunksCreated = chunksCreated;
        this.success = success;
    }
    
    public String getMessage() {
        return message;
    }
    
    public void setMessage(String message) {
        this.message = message;
    }
    
    public int getTotalDocuments() {
        return totalDocuments;
    }
    
    public void setTotalDocuments(int totalDocuments) {
        this.totalDocuments = totalDocuments;
    }
    
    public int getChunksCreated() {
        return chunksCreated;
    }
    
    public void setChunksCreated(int chunksCreated) {
        this.chunksCreated = chunksCreated;
    }
    
    public boolean isSuccess() {
        return success;
    }
    
    public void setSuccess(boolean success) {
        this.success = success;
    }
}
