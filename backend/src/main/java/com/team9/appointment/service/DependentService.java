package com.team9.appointment.service;

import com.team9.appointment.dto.auth.DependentProfileDto;
import com.team9.appointment.dto.auth.SaveDependentRequest;
import com.team9.appointment.entity.DependentProfile;
import com.team9.appointment.entity.User;
import com.team9.appointment.exception.ResourceNotFoundException;
import com.team9.appointment.repository.DependentProfileRepository;
import com.team9.appointment.repository.UserRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DependentService {

    private final DependentProfileRepository dependentRepository;
    private final UserRepository userRepository;

    public DependentService(
            DependentProfileRepository dependentRepository,
            UserRepository userRepository
    ) {
        this.dependentRepository = dependentRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<DependentProfileDto> getMyDependents(Long userId) {
        return dependentRepository.findByUserIdOrderByCreatedAtAsc(userId)
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public DependentProfileDto createDependent(Long userId, SaveDependentRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        DependentProfile profile = new DependentProfile();
        profile.setUser(user);
        applyRequest(profile, request);
        return toDto(dependentRepository.save(profile));
    }

    @Transactional
    public DependentProfileDto updateDependent(Long userId, Long dependentId, SaveDependentRequest request) {
        DependentProfile profile = dependentRepository.findByIdAndUserId(dependentId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Dependent profile not found"));
        applyRequest(profile, request);
        return toDto(dependentRepository.save(profile));
    }

    @Transactional
    public void deleteDependent(Long userId, Long dependentId) {
        DependentProfile profile = dependentRepository.findByIdAndUserId(dependentId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Dependent profile not found"));
        dependentRepository.delete(profile);
    }

    private void applyRequest(DependentProfile profile, SaveDependentRequest request) {
        profile.setFullName(request.getFullName().trim());
        profile.setRelationship(request.getRelationship().trim());
        profile.setAge(request.getAge());
        profile.setPhone(request.getPhone() != null && !request.getPhone().trim().isEmpty()
                ? request.getPhone().trim()
                : null);
        profile.setNotes(request.getNotes() != null && !request.getNotes().trim().isEmpty()
                ? request.getNotes().trim()
                : null);
    }

    private DependentProfileDto toDto(DependentProfile p) {
        DependentProfileDto dto = new DependentProfileDto();
        dto.setId(p.getId());
        dto.setFullName(p.getFullName());
        dto.setRelationship(p.getRelationship());
        dto.setAge(p.getAge());
        dto.setPhone(p.getPhone());
        dto.setNotes(p.getNotes());
        dto.setCreatedAt(p.getCreatedAt());
        return dto;
    }
}
