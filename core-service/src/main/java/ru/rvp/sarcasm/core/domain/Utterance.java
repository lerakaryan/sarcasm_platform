package ru.rvp.sarcasm.core.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "utterances")
public class Utterance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "fragment_id", nullable = false)
    private DialogueFragment fragment;

    /**
     * 0 — целевая реплика, -1, -2, ... — контекст перед ней.
     * Значения отрицательные, поэтому в БД INTEGER, а не unsigned.
     */
    @Column(name = "order_index", nullable = false)
    private int orderIndex;

    /** Ключ объекта в бакете audio-segments (не публичный URL). */
    @Column(name = "audio_minio_url", nullable = false, length = 512)
    private String audioMinioUrl;

    @Column(name = "start_time", nullable = false)
    private double startTime;

    @Column(name = "end_time", nullable = false)
    private double endTime;

    @Column(name = "is_target", nullable = false)
    private boolean target;

    protected Utterance() {
    }

    public Utterance(int orderIndex, String audioMinioUrl, double startTime,
                     double endTime, boolean target) {
        this.orderIndex = orderIndex;
        this.audioMinioUrl = audioMinioUrl;
        this.startTime = startTime;
        this.endTime = endTime;
        this.target = target;
    }

    public Long getId() {
        return id;
    }

    public DialogueFragment getFragment() {
        return fragment;
    }

    void setFragment(DialogueFragment fragment) {
        this.fragment = fragment;
    }

    public int getOrderIndex() {
        return orderIndex;
    }

    public String getAudioMinioUrl() {
        return audioMinioUrl;
    }

    public double getStartTime() {
        return startTime;
    }

    public double getEndTime() {
        return endTime;
    }

    public boolean isTarget() {
        return target;
    }
}
