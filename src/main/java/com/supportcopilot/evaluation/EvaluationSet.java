package com.supportcopilot.evaluation;

import java.util.List;

/**
 * The evaluation dataset, loaded from classpath:evaluation/evaluation-set.json.
 */
public record EvaluationSet(List<EvaluationCase> cases) {

    public EvaluationSet {
        cases = cases == null ? List.of() : List.copyOf(cases);
    }
}
