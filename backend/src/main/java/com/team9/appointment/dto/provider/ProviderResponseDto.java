package com.team9.appointment.dto.provider;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;

public class ProviderResponseDto {

    private Long id;
    private Long userId;
    private String fullName;
    private String email;
    private String phone;
    private String profileImageUrl;
    private String specialization;
    private String departmentOrCategory;
    private String clinicOrLocation;
    private Long branchId;
    private String branchName;
    private String branchCity;
    private String branchAddress;
    private BigDecimal consultationFee;
    private Integer avgServiceMinutes;
    private String bio;
    private Boolean isAvailable;
    private String workingDays;
    private LocalTime workStartTime;
    private LocalTime workEndTime;
    private Integer maxDailyAppointments;
    private List<ProviderBreakDto> breaks;
    private List<ProviderHolidayDto> holidays;
    private long availableSlotCount;
    private double averageRating;
    private long reviewCount;
    private Boolean queuePaused;
    private String queuePauseMessage;
    private List<ProviderServiceOfferingDto> services;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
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

    public long getAvailableSlotCount() {
        return availableSlotCount;
    }

    public void setAvailableSlotCount(long availableSlotCount) {
        this.availableSlotCount = availableSlotCount;
    }

    public double getAverageRating() {
        return averageRating;
    }

    public void setAverageRating(double averageRating) {
        this.averageRating = averageRating;
    }

    public long getReviewCount() {
        return reviewCount;
    }

    public void setReviewCount(long reviewCount) {
        this.reviewCount = reviewCount;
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

    public List<ProviderBreakDto> getBreaks() {
        return breaks;
    }

    public void setBreaks(List<ProviderBreakDto> breaks) {
        this.breaks = breaks;
    }

    public List<ProviderHolidayDto> getHolidays() {
        return holidays;
    }

    public void setHolidays(List<ProviderHolidayDto> holidays) {
        this.holidays = holidays;
    }

    public Long getBranchId() {
        return branchId;
    }

    public void setBranchId(Long branchId) {
        this.branchId = branchId;
    }

    public String getBranchName() {
        return branchName;
    }

    public void setBranchName(String branchName) {
        this.branchName = branchName;
    }

    public String getBranchCity() {
        return branchCity;
    }

    public void setBranchCity(String branchCity) {
        this.branchCity = branchCity;
    }

    public String getBranchAddress() {
        return branchAddress;
    }

    public void setBranchAddress(String branchAddress) {
        this.branchAddress = branchAddress;
    }

    public BigDecimal getConsultationFee() {
        return consultationFee;
    }

    public void setConsultationFee(BigDecimal consultationFee) {
        this.consultationFee = consultationFee;
    }

    public Boolean getQueuePaused() {
        return queuePaused;
    }

    public void setQueuePaused(Boolean queuePaused) {
        this.queuePaused = queuePaused;
    }

    public String getQueuePauseMessage() {
        return queuePauseMessage;
    }

    public void setQueuePauseMessage(String queuePauseMessage) {
        this.queuePauseMessage = queuePauseMessage;
    }

    public List<ProviderServiceOfferingDto> getServices() {
        return services;
    }

    public void setServices(List<ProviderServiceOfferingDto> services) {
        this.services = services;
    }

    public String getProfileImageUrl() {
        return profileImageUrl;
    }

    public void setProfileImageUrl(String profileImageUrl) {
        this.profileImageUrl = profileImageUrl;
    }
}
