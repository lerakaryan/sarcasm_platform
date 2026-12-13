package ru.rvp.sarcasm.core.domain;

public enum FragmentStatus {
    /** Ждёт нарезки воркером. */
    PENDING,
    /** Нарезан, готов к выдаче асессорам. */
    READY,
    /** Ошибка обработки — видна в админ-панели. */
    FAILED
}
