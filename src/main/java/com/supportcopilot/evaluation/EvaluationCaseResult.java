package com.supportcopilot.evaluation;

/**
 * Result of one evaluation case: the answer, whether retrieval found the expected file, and
 * how many citations are valid.
 */
public record EvaluationCaseResult(
        String question,
        String expectedFileName,
        String expectedKeyword,
        boolean retrievalHit,
        int citations,
        int validCitations,
        String answer) {
}
