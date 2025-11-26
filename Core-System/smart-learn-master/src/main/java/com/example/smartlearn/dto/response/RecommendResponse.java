package com.example.smartlearn.dto.response;

import java.util.List;

public class RecommendResponse {
    private List<String> concepts;
    private List<Double> scores;
    public List<String> getConcepts() {
        return concepts;
    }
    public RecommendResponse(){}

    public void setConcepts(List<String> concepts) {
        this.concepts = concepts;
    }
    public List<Double> getScores() {
        return scores;
    }
    public void setScores(List<Double> scores) {
        this.scores = scores;
    }
    public RecommendResponse(List<String> concepts, List<Double> scores) {
        this.concepts = concepts;
        this.scores = scores;
    }
}
