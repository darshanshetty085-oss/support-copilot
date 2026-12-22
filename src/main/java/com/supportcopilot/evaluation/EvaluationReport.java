package com.supportcopilot.evaluation;

import java.util.List;

/**
 * Summary of one evaluation run.
 * retrievalHitRate = retrievalHits / totalQuestions.
 * citationAccuracy = validCitations / citations.
 * Both rates are rounded to 4 decimal places.
 */
public record EvaluationReport(
        int totalQuestions,
        int retrievalHits,
        double retrievalHitRate,
        int citations,
        int validCitations,
        double citationAccuracy,
        List<EvaluationCaseResult> results) {
}
