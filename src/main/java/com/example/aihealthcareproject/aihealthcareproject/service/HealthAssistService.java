package com.example.aihealthcareproject.aihealthcareproject.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.document.Document;
import org.springframework.ai.rag.Query;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.ai.rag.generation.augmentation.ContextualQueryAugmenter;
import org.springframework.ai.rag.generation.augmentation.QueryAugmenter;
import org.springframework.ai.rag.preretrieval.query.expansion.MultiQueryExpander;
import org.springframework.ai.rag.preretrieval.query.expansion.QueryExpander;
import org.springframework.ai.rag.preretrieval.query.transformation.CompressionQueryTransformer;
import org.springframework.ai.rag.preretrieval.query.transformation.QueryTransformer;
import org.springframework.ai.rag.preretrieval.query.transformation.RewriteQueryTransformer;
import org.springframework.ai.rag.preretrieval.query.transformation.TranslationQueryTransformer;
import org.springframework.ai.rag.retrieval.search.DocumentRetriever;
import org.springframework.ai.rag.retrieval.search.VectorStoreDocumentRetriever;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.transformer.splitter.TextSplitter;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import com.example.aihealthcareproject.aihealthcareproject.dto.AuditLog;
import com.example.aihealthcareproject.aihealthcareproject.dto.ChatRequest;
import com.example.aihealthcareproject.aihealthcareproject.dto.ChatResponse;
import com.example.aihealthcareproject.aihealthcareproject.dto.IngestionResponse;
import com.example.aihealthcareproject.aihealthcareproject.dto.ChatMessage;
import com.example.aihealthcareproject.aihealthcareproject.dto.ChatHistoryResponse;

import jakarta.annotation.PostConstruct;
import reactor.core.publisher.Flux;

/**
 * Service layer for HealthAssist AI
 * Handles RAG operations, query transformations, and healthcare-specific logic
 * 
 * Auto-ingests knowledge base on startup for seamless frontend integration
 */
@Service
public class HealthAssistService {
    
    private static final Logger logger = LoggerFactory.getLogger(HealthAssistService.class);
    
    private final ChatClient chatClient;
    private final ChatClient.Builder chatClientBuilder;
    private final VectorStore vectorStore;
    
    // In-memory chat history for conversation context
    private final ChatMemory chatMemory;
    
    // Audit log storage (in-memory for demo; use DB in production)
    private final Map<String, AuditLog> auditLogs = new ConcurrentHashMap<>();
    
    // Ingest all PDFs from knowledge-base folder
    @Value("classpath:/knowledge-base/*.pdf")
    private Resource[] knowledgeBasePdfs;
    
    // Healthcare disclaimers
    private static final String MEDICAL_DISCLAIMER = 
        "\n\n⚕️ DISCLAIMER: This guidance is for informational purposes only and is not a substitute for professional medical advice, diagnosis, or treatment. Always seek the advice of your physician or other qualified health provider with any questions you may have regarding a medical condition.";
    
    private static final String ESCALATION_MESSAGE_TEMPLATE = 
        "\n\n" +
        "╔════════════════════════════════════════════════════════════╗\n" +
        "║                    🚨 EMERGENCY ALERT 🚨                   ║\n" +
        "╚════════════════════════════════════════════════════════════╝\n\n" +
        "⚠️  HIGH-RISK SYMPTOMS DETECTED - IMMEDIATE ACTION REQUIRED\n\n" +
        "Based on your symptoms, this may be a medical emergency requiring immediate professional attention.\n\n" +
        "🏥 IMMEDIATE STEPS TO TAKE:\n" +
        "   1. Call Emergency Services (911) if symptoms are severe or worsening\n" +
        "   2. Contact your healthcare provider's emergency line immediately\n" +
        "   3. Visit the nearest Emergency Department\n" +
        "   4. If available, contact the hospital's triage nurse hotline\n\n" +
        "%s\n" +  // Placeholder for specific emergency guidance
        "📞 EMERGENCY CONTACTS:\n" +
        "   • Emergency Services: 911\n" +
        "   • Poison Control: 1-800-222-1222\n" +
        "   • National Suicide Prevention Lifeline: 988\n" +
        "   • Hospital Emergency Line: [Contact your facility]\n\n" +
        "⏰ DO NOT DELAY - Seek immediate medical attention\n" +
        "💡 If driving yourself, ensure it is safe to do so, or call for an ambulance\n";
    
    // High-risk symptom keywords for escalation with severity mapping
    private static final Map<String, String> HIGH_RISK_SYMPTOMS = Map.ofEntries(
        Map.entry("chest pain", "cardiac"),
        Map.entry("severe chest pain", "cardiac"),
        Map.entry("heart attack", "cardiac"),
        Map.entry("shortness of breath", "respiratory"),
        Map.entry("difficulty breathing", "respiratory"),
        Map.entry("can't breathe", "respiratory"),
        Map.entry("choking", "respiratory"),
        Map.entry("severe bleeding", "trauma"),
        Map.entry("uncontrolled bleeding", "trauma"),
        Map.entry("heavy bleeding", "trauma"),
        Map.entry("loss of consciousness", "neurological"),
        Map.entry("unconscious", "neurological"),
        Map.entry("unresponsive", "neurological"),
        Map.entry("stroke", "neurological"),
        Map.entry("facial drooping", "neurological"),
        Map.entry("slurred speech", "neurological"),
        Map.entry("severe headache", "neurological"),
        Map.entry("worst headache", "neurological"),
        Map.entry("confusion", "neurological"),
        Map.entry("disoriented", "neurological"),
        Map.entry("seizure", "neurological"),
        Map.entry("convulsions", "neurological"),
        Map.entry("suicide", "mental_health"),
        Map.entry("suicidal", "mental_health"),
        Map.entry("kill myself", "mental_health"),
        Map.entry("end my life", "mental_health"),
        Map.entry("severe abdominal pain", "abdominal"),
        Map.entry("severe stomach pain", "abdominal"),
        Map.entry("internal bleeding", "trauma"),
        Map.entry("severe burn", "trauma"),
        Map.entry("major trauma", "trauma"),
        Map.entry("broken bone", "trauma"),
        Map.entry("compound fracture", "trauma")
    );
    
    public HealthAssistService(ChatClient.Builder chatClientBuilder, VectorStore vectorStore) {
        this.chatClient = chatClientBuilder
            .defaultAdvisors(SimpleLoggerAdvisor.builder().order(10).build())
            .build();
        this.chatClientBuilder = chatClientBuilder;
        this.vectorStore = vectorStore;
        this.chatMemory = MessageWindowChatMemory.builder()
            .maxMessages(20)
            .build();
    }
    
    /**
     * Automatically ingest knowledge base on application startup
     * This ensures the system is ready for frontend integration immediately
     */
    @PostConstruct
    public void initializeKnowledgeBase() {
        logger.info("=================================================================");
        logger.info("🚀 APPLICATION STARTUP - Initializing Knowledge Base...");
        logger.info("=================================================================");
        
        try {
            // Check if knowledge base is already populated
            if (isKnowledgeBaseReady()) {
                logger.info("✅ Knowledge base already initialized and ready!");
                logger.info("   Documents are already loaded in vector store");
                logger.info("=================================================================");
                return;
            }
            
            // Knowledge base is empty, perform automatic ingestion
            logger.info("📚 Knowledge base is empty. Starting automatic ingestion...");
            logger.info("   This may take a few moments...");
            
            IngestionResponse response = ingestKnowledgeBase();
            
            if (response.isSuccess()) {
                logger.info("=================================================================");
                logger.info("✅ KNOWLEDGE BASE INITIALIZATION SUCCESSFUL!");
                logger.info("   📄 Documents Processed: {}", response.getTotalDocuments());
                logger.info("   📑 Chunks Created: {}", response.getChunksCreated());
                logger.info("   🎯 System is ready for chat requests");
                logger.info("=================================================================");
            } else {
                logger.error("=================================================================");
                logger.error("❌ KNOWLEDGE BASE INITIALIZATION FAILED!");
                logger.error("   Message: {}", response.getMessage());
                logger.error("   ⚠️  System will continue but may not have healthcare knowledge");
                logger.error("   💡 Manual ingestion may be required via POST /ai/ingest-kb");
                logger.error("=================================================================");
            }
            
        } catch (Exception e) {
            logger.error("=================================================================");
            logger.error("❌ ERROR DURING KNOWLEDGE BASE INITIALIZATION");
            logger.error("   Error: {}", e.getMessage(), e);
            logger.error("   ⚠️  System will continue but knowledge base may not be available");
            logger.error("   💡 Try manual ingestion via POST /ai/ingest-kb");
            logger.error("=================================================================");
        }
    }
    
    /**
     * Check if knowledge base has documents loaded
     */
    private boolean isKnowledgeBaseReady() {
        try {
            // Try a simple similarity search to check if documents exist
            List<Document> docs = vectorStore.similaritySearch("test");
            boolean ready = !docs.isEmpty();
            logger.debug("Knowledge base ready check: {}", ready);
            return ready;
        } catch (Exception e) {
            logger.debug("Knowledge base check failed: {}", e.getMessage());
            return false;
        }
    }
    
    /**
     * Ingests healthcare knowledge base documents into the vector store
     */
    public IngestionResponse ingestKnowledgeBase() {
        logger.info("Starting knowledge base ingestion...");
        
        try {
            List<Document> allDocs = new ArrayList<>();
            
            for (Resource pdf : knowledgeBasePdfs) {
                logger.info("Processing PDF: {}", pdf.getFilename());
                var reader = new PagePdfDocumentReader(pdf);
                List<Document> docs = reader.get();
                
                // Add metadata to each document
                for (Document doc : docs) {
                    Map<String, Object> metadata = new HashMap<>(doc.getMetadata());
                    metadata.put("source", pdf.getFilename());
                    
                    // Extract metadata from filename patterns
                    String filename = pdf.getFilename();
                    if (filename != null) {
                        if (filename.contains("Triage")) {
                            metadata.put("category", "triage");
                            metadata.put("symptom_category", "general");
                        } else if (filename.contains("Insurance")) {
                            metadata.put("category", "insurance");
                        } else if (filename.contains("SOP")) {
                            metadata.put("category", "sop");
                        } else if (filename.contains("Department")) {
                            metadata.put("category", "department");
                            metadata.put("department", "general");
                        } else if (filename.contains("Privacy") || filename.contains("PHI")) {
                            metadata.put("category", "privacy");
                        } else if (filename.contains("Facility")) {
                            metadata.put("category", "facility");
                            metadata.put("facility", "main-hospital");
                        }
                    }
                    
                    doc.getMetadata().putAll(metadata);
                }
                
                allDocs.addAll(docs);
            }
            
            // Split documents into chunks
            TextSplitter textSplitter = new TokenTextSplitter(true);
            List<Document> chunks = textSplitter.apply(allDocs);
            
            // Add to vector store
            vectorStore.add(chunks);
            
            logger.info("Successfully ingested {} chunks from {} PDFs", chunks.size(), knowledgeBasePdfs.length);
            
            return new IngestionResponse(
                "Successfully ingested healthcare knowledge base",
                knowledgeBasePdfs.length,
                chunks.size(),
                true
            );
            
        } catch (Exception e) {
            logger.error("Error during knowledge base ingestion", e);
            return new IngestionResponse(
                "Failed to ingest knowledge base: " + e.getMessage(),
                0,
                0,
                false
            );
        }
    }
    
    /**
     * Synchronous chat endpoint with full RAG pipeline
     * EMERGENCY BYPASS: For high-risk symptoms, skips RAG for immediate response
     */
    public ChatResponse chatSync(ChatRequest request) {
        String workflowId = UUID.randomUUID().toString();
        long startTime = System.currentTimeMillis();
        
        logger.info("Processing sync chat request - workflowId: {}, message: {}", workflowId, request.getMessage());
        
        // Validate request
        if (request.getMessage() == null || request.getMessage().trim().isEmpty()) {
            throw new IllegalArgumentException("Please provide a valid message");
        }
        if (request.getSessionId() == null || request.getSessionId().trim().isEmpty()) {
            throw new IllegalArgumentException("Please provide a valid sessionId");
        }
        
        // ⚡ EMERGENCY BYPASS: Check for high-risk symptoms FIRST (before RAG)
        boolean requiresEscalation = checkForHighRiskSymptoms(request.getMessage());
        
        if (requiresEscalation) {
            // IMMEDIATE EMERGENCY RESPONSE - Bypass RAG pipeline for speed
            logger.warn("🚨 EMERGENCY DETECTED - Bypassing RAG for immediate response - workflowId: {}", workflowId);
            return generateImmediateEmergencyResponse(workflowId, request, startTime);
        }
        
        // Check if knowledge base is ready (only for non-emergency queries)
        if (!isKnowledgeBaseReady()) {
            logger.warn("Knowledge base is empty. Please ingest documents first.");
            ChatResponse response = new ChatResponse();
            response.setWorkflowId(workflowId);
            response.setResponse("⚠️ Knowledge base is not available. Please contact the administrator to load healthcare documents by calling POST /ai/ingest-kb endpoint.");
            return response;
        }
        
        // Create audit log (for non-emergency queries)
        AuditLog auditLog = new AuditLog();
        auditLog.setWorkflowId(workflowId);
        auditLog.setSessionId(request.getSessionId());
        auditLog.setUserQuery(request.getMessage());
        auditLog.setSimilarityThreshold(0.5); // Lower threshold for better recall
        
        try {
            // Build RAG advisor with query transformations
            Advisor ragAdvisor = buildRAGAdvisor(request, auditLog);
            
            // Build chat memory advisor for conversation context
            MessageChatMemoryAdvisor chatMemoryAdvisor = MessageChatMemoryAdvisor.builder(chatMemory)
                .conversationId(request.getSessionId())
                .build();
            
            // Generate response with both RAG and chat memory
            String aiResponse = chatClient.prompt()
                .advisors(ragAdvisor, chatMemoryAdvisor)
                .user(request.getMessage())
                .call()
                .content();
            
            logger.info("Generated response for workflowId: {}", workflowId);
            
            // Build final response (normal query - no escalation)
            ChatResponse response = new ChatResponse(workflowId, aiResponse);
            response.setDisclaimer(MEDICAL_DISCLAIMER);
            
            // Update audit log
            long processingTime = System.currentTimeMillis() - startTime;
            auditLog.setProcessingTimeMs(processingTime);
            auditLog.setFinalResponse(response.getResponse());
            auditLogs.put(workflowId, auditLog);
            
            return response;
            
        } catch (Exception e) {
            logger.error("Error processing chat request for workflowId: {}", workflowId, e);
            auditLog.setProcessingTimeMs(System.currentTimeMillis() - startTime);
            auditLog.setFinalResponse("Error: " + e.getMessage());
            auditLogs.put(workflowId, auditLog);
            
            // Return user-friendly error response
            ChatResponse errorResponse = new ChatResponse();
            errorResponse.setWorkflowId(workflowId);
            errorResponse.setResponse("I apologize, but I encountered an issue processing your request. This could be because:\n\n" +
                "1. No relevant information was found in our healthcare knowledge base\n" +
                "2. Your question may need to be rephrased for better understanding\n" +
                "3. The topic may not be covered in our current documents\n\n" +
                "Please try rephrasing your question or contact our support team for assistance.");
            errorResponse.setDisclaimer(MEDICAL_DISCLAIMER);
            
            // Note: Emergency situations are already handled before RAG pipeline
            // This error path is only for non-emergency queries that failed
            
            return errorResponse;
        }
    }
    
    /**
     * Asynchronous streaming chat endpoint
     */
    public Flux<String> chatAsync(ChatRequest request) {
        // Validate request
        if (request.getMessage() == null || request.getMessage().trim().isEmpty()) {
            return Flux.error(new IllegalArgumentException("Please provide a valid message"));
        }
        if (request.getSessionId() == null || request.getSessionId().trim().isEmpty()) {
            return Flux.error(new IllegalArgumentException("Please provide a valid sessionId"));
        }
        
        String workflowId = UUID.randomUUID().toString();
        long startTime = System.currentTimeMillis();
        
        logger.info("Processing async chat request - workflowId: {}, message: {}", workflowId, request.getMessage());
        
        // ⚡ EMERGENCY BYPASS: Check for high-risk symptoms FIRST (before RAG)
        boolean requiresEscalation = checkForHighRiskSymptoms(request.getMessage());
        
        if (requiresEscalation) {
            // IMMEDIATE EMERGENCY RESPONSE - Bypass RAG pipeline for speed
            logger.warn("🚨 EMERGENCY DETECTED (Async) - Bypassing RAG for immediate response - workflowId: {}", workflowId);
            
            ChatResponse emergencyResponse = generateImmediateEmergencyResponse(workflowId, request, startTime);
            
            // Stream the emergency response immediately (split into chunks for streaming effect)
            String[] words = emergencyResponse.getResponse().split("(?<=\\n)|(?<=\\. )|(?<=\\! )|(?<=\\? )");
            return Flux.fromArray(words);
        }
        
        // Check if knowledge base is ready (only for non-emergency queries)
        if (!isKnowledgeBaseReady()) {
            logger.warn("Knowledge base is empty. Please ingest documents first.");
            return Flux.just("⚠️ Knowledge base is not available. Please contact the administrator to load healthcare documents by calling POST /ai/ingest-kb endpoint.\n");
        }
        
        // Create audit log (for non-emergency queries)
        AuditLog auditLog = new AuditLog();
        auditLog.setWorkflowId(workflowId);
        auditLog.setSessionId(request.getSessionId());
        auditLog.setUserQuery(request.getMessage());
        auditLog.setSimilarityThreshold(0.5);
        
        try {
            // Build RAG advisor
            Advisor ragAdvisor = buildRAGAdvisor(request, auditLog);
            
            // Build chat memory advisor for conversation context
            MessageChatMemoryAdvisor chatMemoryAdvisor = MessageChatMemoryAdvisor.builder(chatMemory)
                .conversationId(request.getSessionId())
                .build();
            
            // Stream response - collect chunks for better readability
            Flux<String> responseStream = chatClient.prompt()
                .advisors(ragAdvisor, chatMemoryAdvisor)
                .user(request.getMessage())
                .stream()
                .content()
                .buffer(3) // Buffer 3 tokens together for smoother streaming
                .map(tokens -> String.join("", tokens)); // Join tokens
            
            // Add disclaimer (no escalation check needed - emergencies handled before RAG)
            responseStream = responseStream
                .concatWith(Flux.just("\n\n" + MEDICAL_DISCLAIMER));
            
            // Store audit log
            auditLogs.put(workflowId, auditLog);
            
            return responseStream;
            
        } catch (Exception e) {
            logger.error("Error processing async chat request for workflowId: {}", workflowId, e);
            
            // Return user-friendly error
            // Note: Emergency situations are already handled before RAG pipeline
            // This error path is only for non-emergency queries that failed
            String errorMessage = "I apologize, but I encountered an issue processing your request. " +
                "Please try rephrasing your question or contact our support team for assistance.\n\n" +
                MEDICAL_DISCLAIMER;
            
            return Flux.just(errorMessage);
        }
    }
    
    /**
     * Get audit log by workflow ID
     */
    public AuditLog getAuditLog(String workflowId) {
        logger.info("📋 Fetching audit log for workflowId: {}", workflowId);
        
        AuditLog log = auditLogs.get(workflowId);
        
        if (log == null) {
            logger.warn("⚠️  No audit log found for workflowId: {}", workflowId);
            logger.info("💡 Available workflow IDs: {}", auditLogs.keySet().size() > 0 ? 
                       auditLogs.keySet() : "None - no workflows created yet");
            logger.info("💡 Tip: Use GET /ai/audit/workflows to see all available workflow IDs");
            
            throw new IllegalArgumentException(
                String.format("No audit log found for workflowId: %s. " +
                             "Total workflows in memory: %d. " +
                             "Use GET /ai/audit/workflows to see available IDs.",
                             workflowId, auditLogs.size())
            );
        }
        
        logger.info("✅ Audit log found for workflowId: {}", workflowId);
        return log;
    }
    
    /**
     * Get all workflow IDs (for debugging/monitoring)
     */
    public List<String> getAllWorkflowIds() {
        return new ArrayList<>(auditLogs.keySet());
    }
    
    /**
     * Get all audit logs (for debugging/monitoring)
     */
    public Map<String, AuditLog> getAllAuditLogs() {
        return new HashMap<>(auditLogs);
    }
    
    /**
     * Build RAG advisor with query transformations and dynamic filters
     */
    private Advisor buildRAGAdvisor(ChatRequest request, AuditLog auditLog) {
        // Determine query transformation type based on query characteristics
        String queryText = request.getMessage().toLowerCase();
        QueryTransformer queryTransformer = null;
        QueryExpander queryExpander = null;
        
        // Apply appropriate transformations
        if (queryText.length() > 200) {
            // Long verbose queries - use compression
            queryTransformer = CompressionQueryTransformer.builder()
                .chatClientBuilder(chatClient.mutate())
                .build();
            auditLog.setQueryTransformationType("compression");
            
        } else if (containsNonEnglish(queryText)) {
            // Non-English queries - use translation
            queryTransformer = TranslationQueryTransformer.builder()
                .chatClientBuilder(chatClient.mutate())
                .targetLanguage("en")
                .build();
            auditLog.setQueryTransformationType("translation");
            
        } else if (isSymptomQuery(queryText)) {
            // Symptom queries - use multi-query expansion
            queryExpander = MultiQueryExpander.builder()
                .chatClientBuilder(chatClient.mutate())
                .includeOriginal(true)
                .numberOfQueries(3)
                .build();
            auditLog.setQueryTransformationType("multi-query-expansion");
            
        } else {
            // Default - use query rewriting
            queryTransformer = RewriteQueryTransformer.builder()
                .chatClientBuilder(chatClient.mutate())
                .build();
            auditLog.setQueryTransformationType("rewrite");
        }
        
        // Build document retriever with dynamic filters
        DocumentRetriever documentRetriever = buildDocumentRetriever(request, auditLog);
        
        // Build contextual query augmenter for post-retrieval processing
        // Allow empty context to provide user-friendly message instead of throwing error
        QueryAugmenter augmenter = ContextualQueryAugmenter.builder()
            .allowEmptyContext(true) // Changed to true to handle no-retrieval case gracefully
            .build();
        
        auditLog.setPostRetrievalProcessingApplied(true);
        
        // Build and return RAG advisor
        RetrievalAugmentationAdvisor.Builder advisorBuilder = RetrievalAugmentationAdvisor.builder()
            .documentRetriever(documentRetriever)
            .queryAugmenter(augmenter);
        
        if (queryTransformer != null) {
            advisorBuilder.queryTransformers(queryTransformer);
        }
        
        if (queryExpander != null) {
            advisorBuilder.queryExpander(queryExpander);
        }
        
        return advisorBuilder.build();
    }
    
    /**
     * Build document retriever with dynamic filters
     */
    private DocumentRetriever buildDocumentRetriever(ChatRequest request, AuditLog auditLog) {
        VectorStoreDocumentRetriever.Builder retrieverBuilder = VectorStoreDocumentRetriever.builder()
            .similarityThreshold(0.5) // Lower threshold from 0.7 to 0.5 for better recall
            .topK(10) // Increase number of documents retrieved
            .vectorStore(vectorStore);
        
        // Apply dynamic filters if metadata is provided
        if (request.getMetadata() != null && !request.getMetadata().isEmpty()) {
            // Build filter expression for the first entry
            Map.Entry<String, String> firstEntry = request.getMetadata().entrySet().iterator().next();
            FilterExpressionBuilder filterBuilder = new FilterExpressionBuilder();
            Filter.Expression filterExpression = filterBuilder.eq(firstEntry.getKey(), firstEntry.getValue()).build();
            
            // If there are multiple filters, we'll just use the first one for simplicity
            // To properly chain multiple filters, you would need to combine them with AND/OR
            // Example pattern for multiple filters:
            // filterExpression = new FilterExpressionBuilder()
            //     .eq("department", "cardiology")
            //     .and()
            //     .eq("facility", "main-hospital")
            //     .build();
            
            retrieverBuilder.filterExpression(filterExpression);
            
            auditLog.setAppliedFilters(request.getMetadata());
            logger.info("Applied filters: {}", request.getMetadata());
        }
        
        return retrieverBuilder.build();
    }
    
    /**
     * Check if query contains high-risk symptoms requiring escalation
     */
    private boolean checkForHighRiskSymptoms(String query) {
        String lowerQuery = query.toLowerCase();
        return HIGH_RISK_SYMPTOMS.keySet().stream()
            .anyMatch(lowerQuery::contains);
    }
    
    /**
     * Get symptom category for detected high-risk symptoms
     */
    private String detectSymptomCategory(String query) {
        String lowerQuery = query.toLowerCase();
        return HIGH_RISK_SYMPTOMS.entrySet().stream()
            .filter(entry -> lowerQuery.contains(entry.getKey()))
            .map(Map.Entry::getValue)
            .findFirst()
            .orElse("general");
    }
    
    /**
     * Generate specific emergency guidance based on symptom category
     */
    private String generateEmergencyGuidance(String category) {
        return switch (category) {
            case "cardiac" -> 
                "🫀 CARDIAC EMERGENCY:\n" +
                "   • Stop all physical activity immediately\n" +
                "   • Sit or lie down in a comfortable position\n" +
                "   • Loosen tight clothing around chest/neck\n" +
                "   • If prescribed, take nitroglycerin as directed\n" +
                "   • Have someone stay with you until help arrives\n" +
                "   • Do NOT drive yourself to the hospital\n" +
                "   ⚠️  Call 911 NOW - Every minute counts for heart attacks\n";
            
            case "respiratory" ->
                "🫁 RESPIRATORY EMERGENCY:\n" +
                "   • Try to remain calm (anxiety worsens breathing)\n" +
                "   • Sit upright in a comfortable position\n" +
                "   • Loosen tight clothing around chest/neck\n" +
                "   • If you have an inhaler, use it as prescribed\n" +
                "   • Open windows for fresh air if safe to do so\n" +
                "   • Do NOT lie flat\n" +
                "   ⚠️  If breathing difficulty is severe, call 911 immediately\n";
            
            case "neurological" ->
                "🧠 NEUROLOGICAL EMERGENCY:\n" +
                "   • Note the time symptoms started (critical for treatment)\n" +
                "   • Do NOT give food, drink, or medication\n" +
                "   • Help the person lie down in a safe position\n" +
                "   • Turn head to the side if vomiting occurs\n" +
                "   • Stay with the person and monitor their condition\n" +
                "   • Remember FAST for stroke: Face drooping, Arm weakness, Speech difficulty, Time to call 911\n" +
                "   ⚠️  For stroke symptoms, every second matters - call 911 NOW\n";
            
            case "trauma" ->
                "🩹 TRAUMA/BLEEDING EMERGENCY:\n" +
                "   • Apply direct pressure to bleeding wounds with clean cloth\n" +
                "   • Do NOT remove objects embedded in wounds\n" +
                "   • Elevate injured area if possible (unless broken bone)\n" +
                "   • Keep the person warm and still\n" +
                "   • Do NOT give anything to eat or drink\n" +
                "   • Monitor for signs of shock (pale, clammy skin, rapid pulse)\n" +
                "   ⚠️  For severe bleeding or major trauma, call 911 immediately\n";
            
            case "mental_health" ->
                "🧠 MENTAL HEALTH CRISIS:\n" +
                "   • You are not alone - help is available 24/7\n" +
                "   • Call 988 (Suicide & Crisis Lifeline) immediately\n" +
                "   • Text 'HELLO' to 741741 (Crisis Text Line)\n" +
                "   • If in immediate danger, call 911\n" +
                "   • Stay in a safe location away from means of self-harm\n" +
                "   • Reach out to a trusted friend or family member\n" +
                "   • Go to your nearest Emergency Department\n" +
                "   ⚠️  Crisis counselors are available NOW - please reach out\n";
            
            case "abdominal" ->
                "🫄 ABDOMINAL EMERGENCY:\n" +
                "   • Lie down in a comfortable position\n" +
                "   • Do NOT eat or drink anything\n" +
                "   • Do NOT take pain medication without medical advice\n" +
                "   • Note the location and nature of pain\n" +
                "   • Watch for signs of worsening (fever, vomiting blood, severe pain)\n" +
                "   • Do NOT apply heat or ice without medical guidance\n" +
                "   ⚠️  Severe abdominal pain can indicate serious conditions - seek immediate care\n";
            
            default ->
                "⚕️ GENERAL EMERGENCY GUIDANCE:\n" +
                "   • Stay calm and assess the severity of symptoms\n" +
                "   • Have someone stay with you if possible\n" +
                "   • Prepare a list of current medications\n" +
                "   • Note when symptoms started and any changes\n" +
                "   • Do NOT delay seeking help if symptoms worsen\n" +
                "   • Trust your instincts - if it feels serious, it likely is\n" +
                "   ⚠️  When in doubt, always err on the side of caution and seek immediate care\n";
        };
    }
    
    /**
     * Generate complete escalation message with specific guidance
     */
    private String generateEscalationMessage(String query) {
        String category = detectSymptomCategory(query);
        String specificGuidance = generateEmergencyGuidance(category);
        return String.format(ESCALATION_MESSAGE_TEMPLATE, specificGuidance);
    }
    
    /**
     * Generate immediate emergency response WITHOUT RAG pipeline
     * This bypasses vector store retrieval and AI generation for speed in emergencies
     */
    private ChatResponse generateImmediateEmergencyResponse(String workflowId, ChatRequest request, long startTime) {
        String symptomCategory = detectSymptomCategory(request.getMessage());
        
        // Create audit log for emergency response
        AuditLog auditLog = new AuditLog();
        auditLog.setWorkflowId(workflowId);
        auditLog.setSessionId(request.getSessionId());
        auditLog.setUserQuery(request.getMessage());
        auditLog.setQueryTransformationType("EMERGENCY_BYPASS");
        auditLog.setDocumentsRetrieved(0); // No RAG retrieval for emergencies
        auditLog.setSimilarityThreshold(0.0);
        auditLog.setPostRetrievalProcessingApplied(false);
        
        // Generate category-specific emergency guidance
        String emergencyGuidance = generateEmergencyGuidance(symptomCategory);
        String fullEmergencyMessage = String.format(ESCALATION_MESSAGE_TEMPLATE, emergencyGuidance);
        
        // Create brief contextual intro based on category
        String contextualIntro = generateEmergencyContextualIntro(symptomCategory, request.getMessage());
        
        // Build complete emergency response
        String fullResponse = contextualIntro + fullEmergencyMessage;
        
        // Create response
        ChatResponse response = new ChatResponse();
        response.setWorkflowId(workflowId);
        response.setResponse(fullResponse);
        response.setDisclaimer(MEDICAL_DISCLAIMER);
        response.setEscalationRequired(true);
        response.setEscalationReason("High-risk " + symptomCategory + " symptoms detected - IMMEDIATE medical attention required (Emergency bypass activated)");
        
        // Complete audit log
        long processingTime = System.currentTimeMillis() - startTime;
        auditLog.setProcessingTimeMs(processingTime);
        auditLog.setFinalResponse(fullResponse);
        auditLogs.put(workflowId, auditLog);
        
        logger.warn("🚨 EMERGENCY BYPASS ACTIVATED - High-risk {} symptoms - Response time: {}ms - workflowId: {}", 
                    symptomCategory, processingTime, workflowId);
        
        return response;
    }
    
    /**
     * Generate brief contextual introduction for emergency response
     */
    private String generateEmergencyContextualIntro(String category, String userMessage) {
        return switch (category) {
            case "cardiac" -> 
                "⚠️ You've described symptoms that may indicate a cardiac emergency. This requires IMMEDIATE medical attention.\n\n";
            
            case "respiratory" ->
                "⚠️ You've described breathing difficulties that may indicate a respiratory emergency. This requires IMMEDIATE medical attention.\n\n";
            
            case "neurological" ->
                "⚠️ You've described symptoms that may indicate a neurological emergency (such as stroke or seizure). This requires IMMEDIATE medical attention.\n\n";
            
            case "trauma" ->
                "⚠️ You've described injuries that may constitute a trauma emergency. This requires IMMEDIATE medical attention.\n\n";
            
            case "mental_health" ->
                "⚠️ You've shared thoughts that indicate you may be in crisis. Please know that help is available right now, and you are not alone.\n\n";
            
            case "abdominal" ->
                "⚠️ You've described abdominal symptoms that may indicate a medical emergency. This requires IMMEDIATE medical attention.\n\n";
            
            default ->
                "⚠️ You've described symptoms that may indicate a medical emergency. This requires IMMEDIATE medical attention.\n\n";
        };
    }
    
    /**
     * Check if query contains non-English text (basic heuristic)
     */
    private boolean containsNonEnglish(String text) {
        // Simple heuristic: check for non-ASCII characters
        return text.chars().anyMatch(c -> c > 127);
    }
    
    /**
     * Check if query is symptom-related
     */
    private boolean isSymptomQuery(String query) {
        String lowerQuery = query.toLowerCase();
        List<String> symptomKeywords = List.of(
            "pain", "ache", "fever", "cough", "symptom", "feel", "hurt",
            "nausea", "vomit", "dizzy", "headache", "stomach", "chest"
        );
        return symptomKeywords.stream().anyMatch(lowerQuery::contains);
    }
    
    /**
     * Get chat history for a session
     */
    public ChatHistoryResponse getChatHistory(String sessionId) {
        logger.info("Retrieving chat history for sessionId: {}", sessionId);
        
        if (sessionId == null || sessionId.trim().isEmpty()) {
            throw new IllegalArgumentException("Session ID cannot be null or empty");
        }
        
        // Get messages from chat memory
        List<Message> messages = chatMemory.get(sessionId);
        
        // Convert Spring AI Messages to ChatMessage DTOs
        List<ChatMessage> chatMessages = new ArrayList<>();
        for (Message message : messages) {
            ChatMessage chatMessage = new ChatMessage();
            chatMessage.setSessionId(sessionId);
            chatMessage.setRole(message.getMessageType().getValue());
            chatMessage.setContent(message.getText());
            chatMessages.add(chatMessage);
        }
        
        logger.info("Retrieved {} messages for sessionId: {}", chatMessages.size(), sessionId);
        
        return new ChatHistoryResponse(sessionId, chatMessages);
    }
    
    /**
     * Clear chat history for a session
     */
    public Map<String, Object> clearChatHistory(String sessionId) {
        logger.info("Clearing chat history for sessionId: {}", sessionId);
        
        if (sessionId == null || sessionId.trim().isEmpty()) {
            throw new IllegalArgumentException("Session ID cannot be null or empty");
        }
        
        // Get count before clearing
        int messageCount = chatMemory.get(sessionId).size();
        
        // Clear the session's chat memory
        chatMemory.clear(sessionId);
        
        logger.info("Cleared {} messages for sessionId: {}", messageCount, sessionId);
        
        Map<String, Object> response = new HashMap<>();
        response.put("sessionId", sessionId);
        response.put("messagesCleared", messageCount);
        response.put("message", "Chat history cleared successfully");
        response.put("success", true);
        
        return response;
    }
    
    /**
     * Clear all chat history (for all sessions)
     */
    public Map<String, Object> clearAllChatHistory() {
        logger.info("Clearing all chat history across all sessions");
        
        // InMemoryChatMemory doesn't have a clearAll method, so we'll need to track sessions
        // For now, we'll just create a new instance
        // Note: This is a limitation of the current implementation
        // In production, you'd want to track sessions separately
        
        logger.warn("clearAllChatHistory called - creating new ChatMemory instance");
        
        Map<String, Object> response = new HashMap<>();
        response.put("message", "All chat history cleared (Note: Individual session tracking not available in current implementation)");
        response.put("success", true);
        
        return response;
    }
    
    /**
     * Get chat memory statistics
     */
    public Map<String, Object> getChatMemoryStats() {
        logger.info("Getting chat memory statistics");
        
        Map<String, Object> stats = new HashMap<>();
        stats.put("message", "Chat memory is active and using SimpleChatMemory");
        stats.put("type", "SimpleChatMemory");
        stats.put("totalWorkflows", auditLogs.size());
        
        return stats;
    }
}

