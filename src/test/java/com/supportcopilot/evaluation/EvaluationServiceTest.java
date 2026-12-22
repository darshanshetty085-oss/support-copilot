package com.supportcopilot.evaluation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.supportcopilot.chat.ChatResponse;
import com.supportcopilot.chat.ChatService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class EvaluationServiceTest {

    private static final String TENANT_ID = "acme";

    @Mock
    private ChatService chatService;

    @Mock
    private EvaluationSetLoader loader;

    private EvaluationService service;

    @BeforeEach
    void setUp() {
        service = new EvaluationService(chatService, loader);
    }

    @Test
    void computesRetrievalHitRateAndCitationAccuracy() {
        when(loader.load()).thenReturn(new EvaluationSet(List.of(
                new EvaluationCase("What is the return window?", "returns-policy.md", "30 days"),
                new EvaluationCase("Do you ship to Mars?", "shipping.md", "Mars"))));

        List<ChatResponse.Source> sources = List.of(
                new ChatResponse.Source(
                        1, "d1", "returns-policy.md", 0, 0.9,
                        "Customers can return unused items within 30 days of delivery."),
                new ChatResponse.Source(
                        2, "d2", "faq.md", 0, 0.8,
                        "Contact support for help."));
        when(chatService.answer("What is the return window?", null, TENANT_ID))
                .thenReturn(new ChatResponse(
                        "You have 30 days [1]. Contact us [2]. More [3].",
                        sources,
                        null));
        when(chatService.answer("Do you ship to Mars?", null, TENANT_ID))
                .thenReturn(new ChatResponse(ChatService.NO_ANSWER, List.of(), null));

        EvaluationReport report = service.run(TENANT_ID);

        assertThat(report.totalQuestions()).isEqualTo(2);
        assertThat(report.retrievalHits()).isEqualTo(1);
        assertThat(report.retrievalHitRate()).isEqualTo(0.5);
        assertThat(report.citations()).isEqualTo(3);
        assertThat(report.validCitations()).isEqualTo(1);
        assertThat(report.citationAccuracy()).isEqualTo(0.3333);
        assertThat(report.results()).hasSize(2);

        EvaluationCaseResult first = report.results().get(0);
        assertThat(first.retrievalHit()).isTrue();
        assertThat(first.citations()).isEqualTo(3);
        assertThat(first.validCitations()).isEqualTo(1);
        assertThat(first.answer()).contains("30 days");

        EvaluationCaseResult second = report.results().get(1);
        assertThat(second.retrievalHit()).isFalse();
        assertThat(second.citations()).isZero();
        assertThat(second.validCitations()).isZero();
    }

    @Test
    void returnsZeroCitationsWhenAnswerHasNone() {
        when(loader.load()).thenReturn(new EvaluationSet(List.of(
                new EvaluationCase("What is the return window?", "returns-policy.md", "30 days"))));
        when(chatService.answer("What is the return window?", null, TENANT_ID))
                .thenReturn(new ChatResponse("No citations here.", List.of(), null));

        EvaluationReport report = service.run(TENANT_ID);

        assertThat(report.totalQuestions()).isEqualTo(1);
        assertThat(report.retrievalHitRate()).isZero();
        assertThat(report.citations()).isZero();
        assertThat(report.validCitations()).isZero();
        assertThat(report.citationAccuracy()).isZero();
    }
}
