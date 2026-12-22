package com.supportcopilot.evaluation;

import com.supportcopilot.chat.ChatResponse;
import com.supportcopilot.chat.ChatService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

/**
 * Runs the evaluation dataset against the knowledge base.
 * Retrieval hit rate: share of questions where the expected file is in the sources.
 * Citation accuracy: share of [n] citations that point to a source holding the expected keyword.
 */
@Service
public class EvaluationService {

    private static final Pattern CITATION = Pattern.compile("\\[(\\d+)]");

    private final ChatService chatService;
    private final EvaluationSetLoader loader;

    public EvaluationService(ChatService chatService, EvaluationSetLoader loader) {
        this.chatService = chatService;
        this.loader = loader;
    }

    public EvaluationReport run(String tenantId) {
        EvaluationSet set = loader.load();
        List<EvaluationCaseResult> results = new ArrayList<>(set.cases().size());
        int retrievalHits = 0;
        int citations = 0;
        int validCitations = 0;

        for (EvaluationCase evaluationCase : set.cases()) {
            ChatResponse response = chatService.answer(evaluationCase.question(), null, tenantId);
            List<ChatResponse.Source> sources = response.sources() == null ? List.of() : response.sources();
            String answer = response.answer() == null ? "" : response.answer();

            boolean retrievalHit = sources.stream()
                    .anyMatch(source -> source.fileName().equalsIgnoreCase(evaluationCase.expectedFileName()));
            if (retrievalHit) {
                retrievalHits++;
            }

            int caseCitations = 0;
            int caseValidCitations = 0;
            Matcher matcher = CITATION.matcher(answer);
            while (matcher.find()) {
                caseCitations++;
                int reference;
                try {
                    reference = Integer.parseInt(matcher.group(1));
                } catch (NumberFormatException ex) {
                    continue;
                }
                if (isCitationValid(reference, sources, evaluationCase.expectedKeyword())) {
                    caseValidCitations++;
                }
            }
            citations += caseCitations;
            validCitations += caseValidCitations;

            results.add(new EvaluationCaseResult(
                    evaluationCase.question(),
                    evaluationCase.expectedFileName(),
                    evaluationCase.expectedKeyword(),
                    retrievalHit,
                    caseCitations,
                    caseValidCitations,
                    answer));
        }

        return new EvaluationReport(
                set.cases().size(),
                retrievalHits,
                rate(retrievalHits, set.cases().size()),
                citations,
                validCitations,
                rate(validCitations, citations),
                List.copyOf(results));
    }

    private static boolean isCitationValid(int reference, List<ChatResponse.Source> sources, String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return false;
        }
        String needle = keyword.trim().toLowerCase(Locale.ROOT);
        for (ChatResponse.Source source : sources) {
            if (source.reference() != reference) {
                continue;
            }
            String snippet = source.snippet() == null ? "" : source.snippet().toLowerCase(Locale.ROOT);
            String fileName = source.fileName() == null ? "" : source.fileName().toLowerCase(Locale.ROOT);
            return snippet.contains(needle) || fileName.contains(needle);
        }
        return false;
    }

    private static double rate(int part, int total) {
        if (total <= 0) {
            return 0.0;
        }
        return BigDecimal.valueOf(part)
                .divide(BigDecimal.valueOf(total), 4, RoundingMode.HALF_UP)
                .doubleValue();
    }
}
