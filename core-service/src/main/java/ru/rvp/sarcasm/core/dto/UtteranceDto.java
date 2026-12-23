package ru.rvp.sarcasm.core.dto;

/** Одна реплика в цепочке: orderIndex 0 — целевая, отрицательные — контекст. */
public record UtteranceDto(int orderIndex, String audioUrl, double start, double end, boolean target) {
}
