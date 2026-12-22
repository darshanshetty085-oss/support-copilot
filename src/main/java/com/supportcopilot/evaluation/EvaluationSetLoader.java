package com.supportcopilot.evaluation;

import java.io.IOException;
import java.io.InputStream;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Loads the evaluation dataset from the classpath.
 */
@Component
public class EvaluationSetLoader {

    public static final String DATASET_PATH = "evaluation/evaluation-set.json";

    private final JsonMapper jsonMapper;

    public EvaluationSetLoader(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    public EvaluationSet load() {
        ClassPathResource resource = new ClassPathResource(DATASET_PATH);
        try (InputStream input = resource.getInputStream()) {
            EvaluationSet set = jsonMapper.readValue(input, EvaluationSet.class);
            if (set == null || set.cases().isEmpty()) {
                throw new IllegalStateException("Evaluation set " + DATASET_PATH + " has no cases.");
            }
            return set;
        } catch (IOException ex) {
            throw new IllegalStateException("Could not read evaluation set " + DATASET_PATH, ex);
        }
    }
}
