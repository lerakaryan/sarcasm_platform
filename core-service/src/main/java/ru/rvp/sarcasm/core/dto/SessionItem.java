package ru.rvp.sarcasm.core.dto;

import java.util.List;

/** Фрагмент, выданный асессору в текущей сессии. */
public record SessionItem(
        Long fragmentId,
        String sourceTitle,
        Integer season,
        Integer episode,
        List<UtteranceDto> utterances) {
}
