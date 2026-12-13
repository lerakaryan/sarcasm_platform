package ru.rvp.sarcasm.core.dto;

import java.util.List;

/** Одна реплика в цепочке: orderIndex 0 — целевая, отрицательные — контекст. */
public record UtteranceDto(int orderIndex, String audioUrl, boolean target) {
}
