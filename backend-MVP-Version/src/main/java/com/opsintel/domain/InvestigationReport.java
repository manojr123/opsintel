package com.opsintel.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "investigation_reports")
public class InvestigationReport {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne
    @JoinColumn(name = "incident_id", nullable = false, unique = true)
    private Incident incident;

    @Lob
    @Column(nullable = false)
    private String factsJson;

    @Lob
    @Column(nullable = false)
    private String hypothesesJson;

    @Lob
    private String openQuestionsJson;

    @Lob
    private String affectedServicesJson;

    @Enumerated(EnumType.STRING)
    private SlaRisk slaRisk;

    @Enumerated(EnumType.STRING)
    private Severity proposedSeverity;

    @Lob
    private String impactRationale;

    @Lob
    private String remediationStepsJson;

    @Lob
    private String stakeholderUpdate;

    @Lob
    private String proposedActionsJson;

    public UUID getId() {
        return id;
    }

    public Incident getIncident() {
        return incident;
    }

    public void setIncident(Incident incident) {
        this.incident = incident;
    }

    public String getFactsJson() {
        return factsJson;
    }

    public void setFactsJson(String factsJson) {
        this.factsJson = factsJson;
    }

    public String getHypothesesJson() {
        return hypothesesJson;
    }

    public void setHypothesesJson(String hypothesesJson) {
        this.hypothesesJson = hypothesesJson;
    }

    public String getOpenQuestionsJson() {
        return openQuestionsJson;
    }

    public void setOpenQuestionsJson(String openQuestionsJson) {
        this.openQuestionsJson = openQuestionsJson;
    }

    public String getAffectedServicesJson() {
        return affectedServicesJson;
    }

    public void setAffectedServicesJson(String affectedServicesJson) {
        this.affectedServicesJson = affectedServicesJson;
    }

    public SlaRisk getSlaRisk() {
        return slaRisk;
    }

    public void setSlaRisk(SlaRisk slaRisk) {
        this.slaRisk = slaRisk;
    }

    public Severity getProposedSeverity() {
        return proposedSeverity;
    }

    public void setProposedSeverity(Severity proposedSeverity) {
        this.proposedSeverity = proposedSeverity;
    }

    public String getImpactRationale() {
        return impactRationale;
    }

    public void setImpactRationale(String impactRationale) {
        this.impactRationale = impactRationale;
    }

    public String getRemediationStepsJson() {
        return remediationStepsJson;
    }

    public void setRemediationStepsJson(String remediationStepsJson) {
        this.remediationStepsJson = remediationStepsJson;
    }

    public String getStakeholderUpdate() {
        return stakeholderUpdate;
    }

    public void setStakeholderUpdate(String stakeholderUpdate) {
        this.stakeholderUpdate = stakeholderUpdate;
    }

    public String getProposedActionsJson() {
        return proposedActionsJson;
    }

    public void setProposedActionsJson(String proposedActionsJson) {
        this.proposedActionsJson = proposedActionsJson;
    }
}
