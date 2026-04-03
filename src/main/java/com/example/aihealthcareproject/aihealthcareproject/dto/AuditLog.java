package com.example.aihealthcareproject.aihealthcareproject.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * DTO for audit log information
 */
public class AuditLog {
    
    private String workflowId;
    private String sessionId;
    private String userQuery;
    private String transformedQuery;
    private List<String> expandedQueries;
    private Map<String, String> appliedFilters;
    private int documentsRetrieved;
    private double similarityThreshold;
    private String finalResponse;
    private LocalDateTime timestamp;
    private long processingTimeMs;
    private String queryTransformationType;
    private boolean postRetrievalProcessingApplied;
    
    public AuditLog() {
        this.timestamp = LocalDateTime.now();
    }
    
    public String getWorkflowId() {
        return workflowId;
    }
    
    public void setWorkflowId(String workflowId) {
        this.workflowId = workflowId;
    }
    
    public String getSessionId() {
        return sessionId;
    }
    
    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }
    
    public String getUserQuery() {
        return userQuery;
    }
    
    public void setUserQuery(String userQuery) {
        this.userQuery = userQuery;
    }
    
    public String getTransformedQuery() {
        return transformedQuery;
    }
    
    public void setTransformedQuery(String transformedQuery) {
        this.transformedQuery = transformedQuery;
    }
    
    public List<String> getExpandedQueries() {
        return expandedQueries;
    }
    
    public void setExpandedQueries(List<String> expandedQueries) {
        this.expandedQueries = expandedQueries;
    }
    
    public Map<String, String> getAppliedFilters() {
        return appliedFilters;
    }
    
    public void setAppliedFilters(Map<String, String> appliedFilters) {
        this.appliedFilters = appliedFilters;
    }
    
    public int getDocumentsRetrieved() {
        return documentsRetrieved;
    }
    
    public void setDocumentsRetrieved(int documentsRetrieved) {
        this.documentsRetrieved = documentsRetrieved;
    }
    
    public double getSimilarityThreshold() {
        return similarityThreshold;
    }
    
    public void setSimilarityThreshold(double similarityThreshold) {
        this.similarityThreshold = similarityThreshold;
    }
    
    public String getFinalResponse() {
        return finalResponse;
    }
    
    public void setFinalResponse(String finalResponse) {
        this.finalResponse = finalResponse;
    }
    
    public LocalDateTime getTimestamp() {
        return timestamp;
    }
    
    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }
    
    public long getProcessingTimeMs() {
        return processingTimeMs;
    }
    
    public void setProcessingTimeMs(long processingTimeMs) {
        this.processingTimeMs = processingTimeMs;
    }
    
    public String getQueryTransformationType() {
        return queryTransformationType;
    }
    
    public void setQueryTransformationType(String queryTransformationType) {
        this.queryTransformationType = queryTransformationType;
    }
    
    public boolean isPostRetrievalProcessingApplied() {
        return postRetrievalProcessingApplied;
    }
    
    public void setPostRetrievalProcessingApplied(boolean postRetrievalProcessingApplied) {
        this.postRetrievalProcessingApplied = postRetrievalProcessingApplied;
    }
}
