package com.example.aihealthcareproject.aihealthcareproject.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.aihealthcareproject.aihealthcareproject.dto.AuditLog;
import com.example.aihealthcareproject.aihealthcareproject.dto.ChatRequest;
import com.example.aihealthcareproject.aihealthcareproject.dto.ChatResponse;
import com.example.aihealthcareproject.aihealthcareproject.dto.ChatHistoryResponse;
import com.example.aihealthcareproject.aihealthcareproject.dto.IngestionResponse;
import com.example.aihealthcareproject.aihealthcareproject.service.HealthAssistService;

import reactor.core.publisher.Flux;

/**
 * REST Controller for HealthAssist AI
 * 
 * Endpoints:
 * - POST /ai/ingest-kb - Ingest healthcare knowledge base
 * - POST /ai/chat/sync - Synchronous chat endpoint
 * - POST /ai/chat/async - Asynchronous streaming chat endpoint
 * - GET /ai/audit/{workflowId} - Get audit log for a workflow
 * - GET /ai/chat/history/{sessionId} - Get chat history for a session
 * - DELETE /ai/chat/history/{sessionId} - Clear chat history for a session
 * - DELETE /ai/chat/history - Clear all chat history
 * - GET /ai/chat/stats - Get chat memory statistics
 */
@RestController
@RequestMapping("/ai")
@CrossOrigin(origins = "http://localhost:4200")
public class HealthAssistController {

    private static final Logger logger = LoggerFactory.getLogger(HealthAssistController.class);

    private final HealthAssistService healthAssistService;

    public HealthAssistController(HealthAssistService healthAssistService) {
        this.healthAssistService = healthAssistService;
    }

    /**
     * Endpoint to ingest healthcare knowledge base documents
     * 
     * US 05: Healthcare Knowledge Base Integration
     * 
     * Example request:
     * POST /ai/ingest-kb
     * 
     * @return IngestionResponse with ingestion details
     */
    @PostMapping("/ingest-kb")
    public ResponseEntity<IngestionResponse> ingestKnowledgeBase() {
        logger.info("Received request to ingest knowledge base");

        try {
            IngestionResponse response = healthAssistService.ingestKnowledgeBase();

            if (response.isSuccess()) {
                return ResponseEntity.ok(response);
            } else {
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
            }

        } catch (Exception e) {
            logger.error("Error ingesting knowledge base", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(new IngestionResponse(
                            "Failed to ingest knowledge base: " + e.getMessage(),
                            0, 0, false));
        }
    }

    /**
     * Synchronous chat endpoint
     * 
     * US 01: Conversational Q&A
     * US 02: Basic Triage Guidance
     * US 03: Synchronous Chat API
     * US 06: Dynamic Metadata Filtering
     * US 07: Query Transformation
     * US 08: Post-Retrieval Document Processing
     * 
     * Example request:
     * POST /ai/chat/sync
     * {
     * "message": "I have a sharp chest pain and shortness of breath.",
     * "sessionId": "session-123",
     * "metadata": {
     * "department": "cardiology",
     * "facility": "main-hospital"
     * }
     * }
     * 
     * @param request ChatRequest containing message, sessionId, and optional
     *                metadata
     * @return ChatResponse with AI-generated response, citations, and disclaimers
     */
    @PostMapping("/chat/sync")
    public ResponseEntity<ChatResponse> chatSync(@RequestBody ChatRequest request) {
        logger.info("Received sync chat request for session: {}", request.getSessionId());

        try {
            // Validate request
            if (request.getMessage() == null || request.getMessage().trim().isEmpty()) {
                return ResponseEntity.badRequest().body(createErrorResponse("Please provide a valid message"));
            }
            if (request.getSessionId() == null || request.getSessionId().trim().isEmpty()) {
                return ResponseEntity.badRequest().body(createErrorResponse("Please provide a valid sessionId"));
            }

            ChatResponse response = healthAssistService.chatSync(request);
            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException e) {
            logger.error("Invalid request", e);
            return ResponseEntity.badRequest().body(createErrorResponse(e.getMessage()));

        } catch (Exception e) {
            logger.error("Error processing sync chat request", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(createErrorResponse("An error occurred while processing your request"));
        }
    }

    /**
     * Asynchronous streaming chat endpoint using Server-Sent Events (SSE)
     * 
     * US 04: Asynchronous Streaming Chat API
     * 
     * Example request:
     * POST /ai/chat/async
     * {
     * "message": "How do I schedule a follow-up with cardiology next week?",
     * "sessionId": "session-123",
     * "metadata": {
     * "department": "cardiology"
     * }
     * }
     * 
     * @param request ChatRequest containing message, sessionId, and optional
     *                metadata
     * @return Flux<String> streaming response tokens
     */
    @PostMapping(value = "/chat/async", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<Flux<String>> chatAsync(@RequestBody ChatRequest request) {
        logger.info("Received async chat request for session: {}", request.getSessionId());

        try {
            // Validate request
            if (request.getMessage() == null || request.getMessage().trim().isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(Flux.just("Error: Please provide a valid message"));
            }
            if (request.getSessionId() == null || request.getSessionId().trim().isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(Flux.just("Error: Please provide a valid sessionId"));
            }

            Flux<String> responseStream = healthAssistService.chatAsync(request);
            return ResponseEntity.ok(responseStream);

        } catch (Exception e) {
            logger.error("Error processing async chat request", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Flux.just("Error: An error occurred while processing your request"));
        }
    }

    /**
     * Alternative async endpoint that returns complete response (non-streaming)
     * 
     * Example request:
     * POST /ai/chat/async-complete
     * {
     * "message": "How do I schedule a follow-up with cardiology next week?",
     * "sessionId": "session-123"
     * }
     * 
     * @param request ChatRequest containing message, sessionId, and optional
     *                metadata
     * @return ChatResponse with complete response (same as sync but processed
     *         asynchronously)
     */
    @PostMapping("/chat/async-complete")
    public ResponseEntity<ChatResponse> chatAsyncComplete(@RequestBody ChatRequest request) {
        logger.info("Received async-complete chat request for session: {}", request.getSessionId());

        try {
            // Validate request
            if (request.getMessage() == null || request.getMessage().trim().isEmpty()) {
                return ResponseEntity.badRequest().body(createErrorResponse("Please provide a valid message"));
            }
            if (request.getSessionId() == null || request.getSessionId().trim().isEmpty()) {
                return ResponseEntity.badRequest().body(createErrorResponse("Please provide a valid sessionId"));
            }

            // Use the same sync method - it's already async-capable via Spring WebFlux
            ChatResponse response = healthAssistService.chatSync(request);
            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException e) {
            logger.error("Invalid request", e);
            return ResponseEntity.badRequest().body(createErrorResponse(e.getMessage()));

        } catch (Exception e) {
            logger.error("Error processing async-complete chat request", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(createErrorResponse("An error occurred while processing your request"));
        }
    }

    /**
     * Get audit log for a specific workflow
     * 
     * US 06: Dynamic Metadata Filtering (audit requirement)
     * 
     * Example request:
     * GET /ai/audit/550e8400-e29b-41d4-a716-446655440000
     * 
     * @param workflowId The unique workflow identifier
     * @return AuditLog containing detailed workflow information
     */
    @GetMapping("/audit/{workflowId}")
    public ResponseEntity<?> getAuditLog(@PathVariable String workflowId) {
        logger.info("Received request for audit log: {}", workflowId);

        try {
            AuditLog auditLog = healthAssistService.getAuditLog(workflowId);
            return ResponseEntity.ok(auditLog);

        } catch (IllegalArgumentException e) {
            logger.error("Audit log not found for workflowId: {}", workflowId);
            
            // Get available workflow IDs for helpful error message
            java.util.List<String> availableIds = healthAssistService.getAllWorkflowIds();
            
            // Create detailed error response
            java.util.Map<String, Object> errorResponse = new java.util.HashMap<>();
            errorResponse.put("error", "Audit log not found");
            errorResponse.put("workflowId", workflowId);
            errorResponse.put("message", e.getMessage());
            errorResponse.put("totalWorkflowsInMemory", availableIds.size());
            
            if (availableIds.isEmpty()) {
                errorResponse.put("suggestion", "No workflows have been created yet. Please make a chat request first to generate a workflow ID.");
                errorResponse.put("hint", "Use POST /ai/chat/sync or POST /ai/chat/async to create a workflow");
            } else {
                errorResponse.put("suggestion", "Use GET /ai/audit/workflows to see all available workflow IDs");
                errorResponse.put("availableWorkflowIds", availableIds.size() <= 5 ? availableIds : availableIds.subList(0, 5));
                if (availableIds.size() > 5) {
                    errorResponse.put("note", "Showing first 5 of " + availableIds.size() + " available workflow IDs");
                }
            }
            
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(errorResponse);

        } catch (Exception e) {
            logger.error("Error retrieving audit log", e);
            
            java.util.Map<String, Object> errorResponse = new java.util.HashMap<>();
            errorResponse.put("error", "Internal server error");
            errorResponse.put("message", "An unexpected error occurred while retrieving the audit log");
            errorResponse.put("workflowId", workflowId);
            
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
        }
    }

    /**
     * Get all workflow IDs (for debugging/monitoring)
     * 
     * Example request:
     * GET /ai/audit/workflows
     * 
     * @return List of all workflow IDs
     */
    @GetMapping("/audit/workflows")
    public ResponseEntity<java.util.List<String>> getAllWorkflowIds() {
        logger.info("Received request for all workflow IDs");

        try {
            java.util.List<String> workflowIds = healthAssistService.getAllWorkflowIds();
            return ResponseEntity.ok(workflowIds);

        } catch (Exception e) {
            logger.error("Error retrieving workflow IDs", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Get all audit logs (for debugging/monitoring)
     * 
     * Example request:
     * GET /ai/audit/all
     * 
     * @return Map of all audit logs
     */
    @GetMapping("/audit/all")
    public ResponseEntity<java.util.Map<String, AuditLog>> getAllAuditLogs() {
        logger.info("Received request for all audit logs");

        try {
            java.util.Map<String, AuditLog> auditLogs = healthAssistService.getAllAuditLogs();
            return ResponseEntity.ok(auditLogs);

        } catch (Exception e) {
            logger.error("Error retrieving all audit logs", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Helper method to create error responses
     */
    private ChatResponse createErrorResponse(String errorMessage) {
        ChatResponse response = new ChatResponse();
        response.setResponse(errorMessage);
        return response;
    }
    
    /**
     * Get chat history for a session
     * 
     * Example request:
     * GET /ai/chat/history/session-123
     * 
     * @param sessionId The session identifier
     * @return ChatHistoryResponse containing all messages in the session
     */
    @GetMapping("/chat/history/{sessionId}")
    public ResponseEntity<?> getChatHistory(@PathVariable String sessionId) {
        logger.info("Received request for chat history: {}", sessionId);
        
        try {
            ChatHistoryResponse history = healthAssistService.getChatHistory(sessionId);
            return ResponseEntity.ok(history);
            
        } catch (IllegalArgumentException e) {
            logger.error("Invalid session ID: {}", sessionId);
            
            java.util.Map<String, Object> errorResponse = new java.util.HashMap<>();
            errorResponse.put("error", "Invalid session ID");
            errorResponse.put("sessionId", sessionId);
            errorResponse.put("message", e.getMessage());
            
            return ResponseEntity.badRequest().body(errorResponse);
            
        } catch (Exception e) {
            logger.error("Error retrieving chat history", e);
            
            java.util.Map<String, Object> errorResponse = new java.util.HashMap<>();
            errorResponse.put("error", "Internal server error");
            errorResponse.put("message", "An unexpected error occurred while retrieving chat history");
            errorResponse.put("sessionId", sessionId);
            
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
        }
    }
    
    /**
     * Clear chat history for a specific session
     * 
     * Example request:
     * DELETE /ai/chat/history/session-123
     * 
     * @param sessionId The session identifier
     * @return Success message with count of cleared messages
     */
    @DeleteMapping("/chat/history/{sessionId}")
    public ResponseEntity<?> clearChatHistory(@PathVariable String sessionId) {
        logger.info("Received request to clear chat history: {}", sessionId);
        
        try {
            java.util.Map<String, Object> response = healthAssistService.clearChatHistory(sessionId);
            return ResponseEntity.ok(response);
            
        } catch (IllegalArgumentException e) {
            logger.error("Invalid session ID: {}", sessionId);
            
            java.util.Map<String, Object> errorResponse = new java.util.HashMap<>();
            errorResponse.put("error", "Invalid session ID");
            errorResponse.put("sessionId", sessionId);
            errorResponse.put("message", e.getMessage());
            errorResponse.put("success", false);
            
            return ResponseEntity.badRequest().body(errorResponse);
            
        } catch (Exception e) {
            logger.error("Error clearing chat history", e);
            
            java.util.Map<String, Object> errorResponse = new java.util.HashMap<>();
            errorResponse.put("error", "Internal server error");
            errorResponse.put("message", "An unexpected error occurred while clearing chat history");
            errorResponse.put("sessionId", sessionId);
            errorResponse.put("success", false);
            
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
        }
    }
    
    /**
     * Clear all chat history (for all sessions)
     * 
     * Example request:
     * DELETE /ai/chat/history
     * 
     * @return Success message
     */
    @DeleteMapping("/chat/history")
    public ResponseEntity<?> clearAllChatHistory() {
        logger.info("Received request to clear all chat history");
        
        try {
            java.util.Map<String, Object> response = healthAssistService.clearAllChatHistory();
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            logger.error("Error clearing all chat history", e);
            
            java.util.Map<String, Object> errorResponse = new java.util.HashMap<>();
            errorResponse.put("error", "Internal server error");
            errorResponse.put("message", "An unexpected error occurred while clearing all chat history");
            errorResponse.put("success", false);
            
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
        }
    }
    
    /**
     * Get chat memory statistics
     * 
     * Example request:
     * GET /ai/chat/stats
     * 
     * @return Chat memory statistics
     */
    @GetMapping("/chat/stats")
    public ResponseEntity<?> getChatMemoryStats() {
        logger.info("Received request for chat memory statistics");
        
        try {
            java.util.Map<String, Object> stats = healthAssistService.getChatMemoryStats();
            return ResponseEntity.ok(stats);
            
        } catch (Exception e) {
            logger.error("Error retrieving chat memory stats", e);
            
            java.util.Map<String, Object> errorResponse = new java.util.HashMap<>();
            errorResponse.put("error", "Internal server error");
            errorResponse.put("message", "An unexpected error occurred while retrieving stats");
            
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
        }
    }
}
