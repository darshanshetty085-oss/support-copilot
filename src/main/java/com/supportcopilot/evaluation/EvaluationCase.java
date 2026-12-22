package com.supportcopilot.evaluation;

/**
 * One test question for the evaluation run. The expected file name must appear in the
 * retrieved sources, and the expected keyword must appear in a cited source to count as a
 * valid citation.
 */
public record EvaluationCase(
        String question,
        String expectedFileName,
        String expectedKeyword) {
}
