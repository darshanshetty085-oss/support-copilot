package com.supportcopilot;

import static org.assertj.core.api.Assertions.assertThat;

import com.supportcopilot.agent.AgentController;
import com.supportcopilot.agent.OrderController;
import com.supportcopilot.agent.OrderService;
import com.supportcopilot.agent.RefundController;
import com.supportcopilot.agent.RefundService;
import com.supportcopilot.agent.SupportAgentService;
import com.supportcopilot.agent.TicketService;
import com.supportcopilot.chat.AnswerGenerator;
import com.supportcopilot.chat.ChatController;
import com.supportcopilot.chat.ChatService;
import com.supportcopilot.chat.OpenAiAnswerGenerator;
import com.supportcopilot.common.AppMetrics;
import com.supportcopilot.config.RagProperties;
import com.supportcopilot.document.DocumentController;
import com.supportcopilot.document.DocumentIngestionService;
import com.supportcopilot.document.DocumentRepository;
import com.supportcopilot.evaluation.EvaluationController;
import com.supportcopilot.evaluation.EvaluationService;
import com.supportcopilot.evaluation.EvaluationSet;
import com.supportcopilot.evaluation.EvaluationSetLoader;
import com.supportcopilot.memory.ConversationMemory;
import com.supportcopilot.memory.MemoryProperties;
import com.supportcopilot.security.AuthController;
import com.supportcopilot.security.AuthService;
import com.supportcopilot.security.SecurityProperties;
import com.supportcopilot.security.UserRepository;
import io.micrometer.core.instrument.MeterRegistry;
import io.qdrant.client.QdrantClient;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * Checks that the application context starts without PostgreSQL, Qdrant or an OpenAI key.
 * H2 replaces PostgreSQL. The AI model and vector store beans are mocked, and the external
 * auto-configurations are switched off.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:support_copilot;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.ai.openai.api-key=test-key",
        "spring.ai.model.chat=none",
        "spring.ai.model.embedding=none",
        "spring.ai.vectorstore.type=none"
})
class SupportCopilotApplicationTests {

    @MockitoBean
    private ChatModel chatModel;

    @MockitoBean
    private EmbeddingModel embeddingModel;

    @MockitoBean
    private VectorStore vectorStore;

    @MockitoBean
    private QdrantClient qdrantClient;

    @Autowired
    private ApplicationContext context;

    @Autowired
    private DocumentIngestionService ingestionService;

    @Autowired
    private DocumentRepository documentRepository;

    @Autowired
    private ChatService chatService;

    @Autowired
    private AnswerGenerator answerGenerator;

    @Autowired
    private DocumentController documentController;

    @Autowired
    private ChatController chatController;

    @Autowired
    private RagProperties ragProperties;

    @Autowired
    private AuthController authController;

    @Autowired
    private AuthService authService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private JwtDecoder jwtDecoder;

    @Autowired
    private SecurityProperties securityProperties;

    @Autowired
    private ConversationMemory conversationMemory;

    @Autowired
    private MemoryProperties memoryProperties;

    @Autowired
    private AppMetrics appMetrics;

    @Autowired
    private MeterRegistry meterRegistry;

    @Autowired
    private SupportAgentService supportAgentService;

    @Autowired
    private AgentController agentController;

    @Autowired
    private OrderService orderService;

    @Autowired
    private OrderController orderController;

    @Autowired
    private RefundService refundService;

    @Autowired
    private RefundController refundController;

    @Autowired
    private TicketService ticketService;

    @Autowired
    private EvaluationSetLoader evaluationSetLoader;

    @Autowired
    private EvaluationService evaluationService;

    @Autowired
    private EvaluationController evaluationController;

    @Test
    void contextLoadsWithMockedAiAndVectorStore() {
        assertThat(context).isNotNull();
        assertThat(ingestionService).isNotNull();
        assertThat(documentRepository).isNotNull();
        assertThat(chatService).isNotNull();
        assertThat(documentController).isNotNull();
        assertThat(chatController).isNotNull();
        assertThat(answerGenerator).isInstanceOf(OpenAiAnswerGenerator.class);
        assertThat(ragProperties.getChunkSize()).isEqualTo(500);
        assertThat(ragProperties.getTopK()).isEqualTo(5);
        assertThat(ragProperties.getSimilarityThreshold()).isEqualTo(0.5);
        assertThat(documentRepository.count()).isZero();
        assertThat(authController).isNotNull();
        assertThat(authService).isNotNull();
        assertThat(userRepository.count()).isZero();
        assertThat(passwordEncoder).isNotNull();
        assertThat(jwtEncoder).isNotNull();
        assertThat(jwtDecoder).isNotNull();
        assertThat(securityProperties.getJwtTtlMinutes()).isEqualTo(60);
        assertThat(securityProperties.getJwtSecret()).hasSizeGreaterThanOrEqualTo(32);

        assertThat(conversationMemory).isNotNull();
        assertThat(memoryProperties.getMaxMessages()).isEqualTo(10);
        assertThat(appMetrics).isNotNull();
        assertThat(meterRegistry).isNotNull();
        assertThat(supportAgentService).isNotNull();
        assertThat(agentController).isNotNull();
        assertThat(orderService).isNotNull();
        assertThat(orderController).isNotNull();
        assertThat(refundService).isNotNull();
        assertThat(refundController).isNotNull();
        assertThat(ticketService).isNotNull();
        assertThat(evaluationService).isNotNull();
        assertThat(evaluationController).isNotNull();
    }

    @Test
    void evaluationSetLoadsFromClasspath() {
        EvaluationSet set = evaluationSetLoader.load();

        assertThat(set.cases()).hasSize(4);
        assertThat(set.cases().get(0).expectedFileName()).isEqualTo("returns-policy.md");
        assertThat(set.cases()).allSatisfy(evaluationCase -> {
            assertThat(evaluationCase.question()).isNotBlank();
            assertThat(evaluationCase.expectedKeyword()).isNotBlank();
        });
    }

    @Test
    void conversationMemoryStoresMessagesInOrderAndIsolatesUsersAndTenants() {
        String conversationId = "22222222-2222-2222-2222-222222222222";

        conversationMemory.saveExchange(conversationId, "tenant-a", "user-a", "First question?", "First answer.");
        conversationMemory.saveExchange(conversationId, "tenant-a", "user-a", "Second question?", "Second answer.");
        conversationMemory.saveExchange(conversationId, "tenant-b", "user-a", "Other tenant?", "Other answer.");
        conversationMemory.saveExchange(conversationId, "tenant-a", "user-b", "Other user?", "Other answer.");

        List<String> contents = conversationMemory
                .recentMessages(conversationId, "tenant-a", "user-a", 10)
                .stream()
                .map(message -> message.content())
                .toList();

        assertThat(contents).containsExactly(
                "First question?", "First answer.", "Second question?", "Second answer.");

        List<String> limited = conversationMemory
                .recentMessages(conversationId, "tenant-a", "user-a", 2)
                .stream()
                .map(message -> message.content())
                .toList();

        assertThat(limited).containsExactly("Second question?", "Second answer.");
        assertThat(conversationMemory.recentMessages(conversationId, "tenant-c", "user-a", 10)).isEmpty();
    }
}
