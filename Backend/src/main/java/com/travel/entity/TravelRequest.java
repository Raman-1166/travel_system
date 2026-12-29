package com.travel.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.*;

import com.travel.enums.RequestStatus;

@Entity
@Table(name = "travel_request")
public class TravelRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "user_id")
    private User user;

    private String source;

    private String destination;

    private String purpose;

    private LocalDate startDate;

    private LocalDate endDate;

    private Double budget;

    private String transportMode;

    private String accommodation;

    @Column(length = 3000)
    private String description;

    @Enumerated(EnumType.STRING)
    private RequestStatus status;

    private Boolean policyViolated = false;

    @Column(length = 1000)
    private String policyViolationReason;

    private String documentUrl;

    @Column(length = 1000)
    private String managerComment;

    @Column(length = 1000)
    private String financeComment;

    private Double approvedAmount;

    private Boolean itineraryCreated = false;

    private Boolean travelStarted = false;

    private Boolean expenseSubmitted = false;

    private Boolean reimbursed = false;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public String getDestination() {
        return destination;
    }

    public void setDestination(String destination) {
        this.destination = destination;
    }

    public String getPurpose() {
        return purpose;
    }

    public void setPurpose(String purpose) {
        this.purpose = purpose;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }

    public Double getBudget() {
        return budget;
    }

    public void setBudget(Double budget) {
        this.budget = budget;
    }

    public String getTransportMode() {
        return transportMode;
    }

    public void setTransportMode(String transportMode) {
        this.transportMode = transportMode;
    }

    public String getAccommodation() {
        return accommodation;
    }

    public void setAccommodation(String accommodation) {
        this.accommodation = accommodation;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public RequestStatus getStatus() {
        return status;
    }

    public void setStatus(RequestStatus status) {
        this.status = status;
    }

    public Boolean getPolicyViolated() {
        return policyViolated;
    }

    public void setPolicyViolated(Boolean policyViolated) {
        this.policyViolated = policyViolated;
    }

    public String getPolicyViolationReason() {
        return policyViolationReason;
    }

    public void setPolicyViolationReason(String policyViolationReason) {
        this.policyViolationReason = policyViolationReason;
    }

    public String getDocumentUrl() {
        return documentUrl;
    }

    public void setDocumentUrl(String documentUrl) {
        this.documentUrl = documentUrl;
    }

    public String getManagerComment() {
        return managerComment;
    }

    public void setManagerComment(String managerComment) {
        this.managerComment = managerComment;
    }

    public String getFinanceComment() {
        return financeComment;
    }

    public void setFinanceComment(String financeComment) {
        this.financeComment = financeComment;
    }

    public Double getApprovedAmount() {
        return approvedAmount;
    }

    public void setApprovedAmount(Double approvedAmount) {
        this.approvedAmount = approvedAmount;
    }

    public Boolean getItineraryCreated() {
        return itineraryCreated;
    }

    public void setItineraryCreated(Boolean itineraryCreated) {
        this.itineraryCreated = itineraryCreated;
    }

    public Boolean getTravelStarted() {
        return travelStarted;
    }

    public void setTravelStarted(Boolean travelStarted) {
        this.travelStarted = travelStarted;
    }

    public Boolean getExpenseSubmitted() {
        return expenseSubmitted;
    }

    public void setExpenseSubmitted(Boolean expenseSubmitted) {
        this.expenseSubmitted = expenseSubmitted;
    }

    public Boolean getReimbursed() {
        return reimbursed;
    }

    public void setReimbursed(Boolean reimbursed) {
        this.reimbursed = reimbursed;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
