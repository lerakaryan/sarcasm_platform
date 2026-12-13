package ru.rvp.sarcasm.core.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

@Entity
@Table(name = "dialogue_fragments")
public class DialogueFragment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "source_id", nullable = false)
    private ContentSource source;

    private Integer season;

    private Integer episode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private FragmentStatus status = FragmentStatus.PENDING;

    @Column(name = "is_gold_standard", nullable = false)
    private boolean goldStandard = false;

    @Column(name = "gold_label")
    private Boolean goldLabel;

    @Column(name = "annotations_count", nullable = false)
    private int annotationsCount = 0;

    /** Консенсус в диапазоне [-1.0; +1.0]. Денормализовано, пересчёт O(1). */
    @Column(name = "weighted_score", nullable = false, precision = 5, scale = 4)
    private BigDecimal weightedScore = BigDecimal.ZERO;

    @Column(name = "total_weight", nullable = false, precision = 8, scale = 4)
    private BigDecimal totalWeight = BigDecimal.ZERO;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @OneToMany(mappedBy = "fragment", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("orderIndex ASC")
    private List<Utterance> utterances = new ArrayList<>();

    protected DialogueFragment() {
    }

    public DialogueFragment(ContentSource source, Integer season, Integer episode) {
        this.source = source;
        this.season = season;
        this.episode = episode;
    }

    public void addUtterance(Utterance utterance) {
        utterance.setFragment(this);
        this.utterances.add(utterance);
    }

    public Long getId() {
        return id;
    }

    public ContentSource getSource() {
        return source;
    }

    public Integer getSeason() {
        return season;
    }

    public void setSeason(Integer season) {
        this.season = season;
    }

    public Integer getEpisode() {
        return episode;
    }

    public void setEpisode(Integer episode) {
        this.episode = episode;
    }

    public FragmentStatus getStatus() {
        return status;
    }

    public void setStatus(FragmentStatus status) {
        this.status = status;
    }

    public boolean isGoldStandard() {
        return goldStandard;
    }

    public void setGoldStandard(boolean goldStandard) {
        this.goldStandard = goldStandard;
    }

    public Boolean getGoldLabel() {
        return goldLabel;
    }

    public void setGoldLabel(Boolean goldLabel) {
        this.goldLabel = goldLabel;
    }

    public int getAnnotationsCount() {
        return annotationsCount;
    }

    public BigDecimal getWeightedScore() {
        return weightedScore;
    }

    public BigDecimal getTotalWeight() {
        return totalWeight;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public List<Utterance> getUtterances() {
        return utterances;
    }
}
