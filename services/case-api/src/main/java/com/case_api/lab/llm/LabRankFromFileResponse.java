package com.case_api.lab.llm;

/**
 * LAB: model text returned from {@code POST /lab/llm/rank-from-file}.
 */
public record LabRankFromFileResponse(String packet, String modelText) {
}
