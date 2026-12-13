package com.team9.appointment.dto.provider;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalTime;

public class UpdateProviderProfileRequest {

    @NotBlank(message = "Specialization is required")
    private String specialization;

    @NotBlank(message = "Department or category is required")
    private String departmentOrCategory;

    private String clinicOrLocation;

    @NotNull(message = "Average service minutes is required")
    @Min(value = 5, message = "Average service duration must be at least 5 minutes")
    @Max(value = 180, message = "Average service duration cannot exceed 180 minutes")
    private Integer avgServiceMinutes;

    private String bio;

    @NotNull(message = "Availability flag is required")
    private Boolean isAvailable;

    private String workingDays;
    private LocalTime workStartTime;
    private LocalTime workEndTime;

    @Min(value = 1, message = "Daily booking limit must be at least 1")
    @Max(value = 500, message = "Daily booking limit cannot exceed 500")
    private Integer maxDailyAppointments;
    private Long branchId;
    private BigDecimal consultationFee;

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

    public Long getBranchId() {
        return branchId;
    }

    public void setBranchId(Long branchId) {
        this.branchId = branchId;
    }

    public BigDecimal getConsultationFee() {
        return consultationFee;
    }

    public void setConsultationFee(BigDecimal consultationFee) {
        this.consultationFee = consultationFee;
    }
}
