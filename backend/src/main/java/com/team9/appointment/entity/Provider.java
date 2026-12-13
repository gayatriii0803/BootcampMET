package com.team9.appointment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
@Table(
    name = "providers",
    indexes = {
        @Index(name = "idx_providers_spec", columnList = "specialization"),
        @Index(name = "idx_providers_avail", columnList = "is_available")
    }
)
public class Provider {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(nullable = false, length = 120)
    private String specialization;

    @Column(name = "department_or_category", nullable = false, length = 100)
    private String departmentOrCategory;

    @Column(name = "clinic_or_location", length = 180)
    private String clinicOrLocation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "branch_id")
    private Branch branch;

    @Column(name = "consultation_fee", precision = 10, scale = 2)
    private BigDecimal consultationFee = new BigDecimal("500.00");

    @Column(name = "avg_service_minutes", nullable = false)
    private Integer avgServiceMinutes = 15;

    @Column(columnDefinition = "TEXT")
    private String bio;

    @Column(name = "is_available", nullable = false)
    private Boolean isAvailable = true;

    @Column(name = "working_days", length = 100)
    private String workingDays = "MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY,SATURDAY,SUNDAY";

    @Column(name = "work_start_time")
    private LocalTime workStartTime = LocalTime.of(9, 0);

    @Column(name = "work_end_time")
    private LocalTime workEndTime = LocalTime.of(18, 0);

    @Column(name = "max_daily_appointments")
    private Integer maxDailyAppointments = 40;

    @Column(name = "queue_paused")
    private Boolean queuePaused = false;

    @Column(name = "queue_pause_message", length = 255)
    private String queuePauseMessage;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public Provider() {
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.avgServiceMinutes == null || this.avgServiceMinutes <= 0) {
            this.avgServiceMinutes = 15;
        }
        if (this.isAvailable == null) {
            this.isAvailable = true;
        }
        if (this.consultationFee == null) {
            this.consultationFee = new BigDecimal("500.00");
        }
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

    public String getSpecialization() {
        return specialization;
    }

    public void setSpecialization(String specialization) {
        this.specialization = specialization;
    }

    public String getDepartmentOrCategory() {
        return departmentOrCategory;
    }

    public void setDepartmentOrCategory(String departmentOrCategory) {
        this.departmentOrCategory = departmentOrCategory;
    }

    public String getClinicOrLocation() {
        return clinicOrLocation;
    }

    public void setClinicOrLocation(String clinicOrLocation) {
        this.clinicOrLocation = clinicOrLocation;
    }

    public Integer getAvgServiceMinutes() {
        return avgServiceMinutes;
    }

    public void setAvgServiceMinutes(Integer avgServiceMinutes) {
        this.avgServiceMinutes = avgServiceMinutes;
    }

    public String getBio() {
        return bio;
    }

    public void setBio(String bio) {
        this.bio = bio;
    }

    public Boolean getIsAvailable() {
        return isAvailable;
    }

    public void setIsAvailable(Boolean isAvailable) {
        this.isAvailable = isAvailable;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public String getWorkingDays() {
        return workingDays;
    }

    public void setWorkingDays(String workingDays) {
        this.workingDays = workingDays;
    }

    public LocalTime getWorkStartTime() {
        return workStartTime;
    }

    public void setWorkStartTime(LocalTime workStartTime) {
        this.workStartTime = workStartTime;
    }

    public LocalTime getWorkEndTime() {
        return workEndTime;
    }

    public void setWorkEndTime(LocalTime workEndTime) {
        this.workEndTime = workEndTime;
    }

    public Integer getMaxDailyAppointments() {
        return maxDailyAppointments;
    }

    public void setMaxDailyAppointments(Integer maxDailyAppointments) {
        this.maxDailyAppointments = maxDailyAppointments;
    }

    public Branch getBranch() {
        return branch;
    }

    public void setBranch(Branch branch) {
        this.branch = branch;
    }

    public BigDecimal getConsultationFee() {
        return consultationFee != null ? consultationFee : new BigDecimal("500.00");
    }

    public void setConsultationFee(BigDecimal consultationFee) {
        this.consultationFee = consultationFee;
    }

    public Boolean getQueuePaused() {
        return Boolean.TRUE.equals(queuePaused);
    }

    public void setQueuePaused(Boolean queuePaused) {
        this.queuePaused = Boolean.TRUE.equals(queuePaused);
    }

    public String getQueuePauseMessage() {
        return queuePauseMessage;
    }

    public void setQueuePauseMessage(String queuePauseMessage) {
        this.queuePauseMessage = queuePauseMessage;
    }
}
