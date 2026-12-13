package ru.rvp.sarcasm.core.domain;

import java.time.Instant;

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
@Table(name = "annotations")
public class Annotation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "fragment_id", nullable = false)
    private DialogueFragment fragment;

    @Column(name = "is_sarcasm", nullable = false)
    private boolean sarcasm;

    /** 1..5; NULL -> при расчёте подставляется 3. */
    private Integer confidence;

    /** false у нетрастовых асессоров (shadowban) — не идёт в скоринг. */
    @Column(name = "is_valid", nullable = false)
    private boolean valid = true;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected Annotation() {
    }

    public Annotation(User user, DialogueFragment fragment, boolean sarcasm, Integer confidence, boolean valid) {
        this.user = user;
        this.fragment = fragment;
        this.sarcasm = sarcasm;
        this.confidence = confidence;
        this.valid = valid;
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public DialogueFragment getFragment() {
        return fragment;
    }

    public boolean isSarcasm() {
        return sarcasm;
    }

    public Integer getConfidence() {
        return confidence;
    }

    public boolean isValid() {
        return valid;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
