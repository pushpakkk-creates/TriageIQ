package com.example.TriageIQ.Service.UserService;

import com.example.TriageIQ.DTO.RequestDTO.ChangePasswordRequest;
import com.example.TriageIQ.DTO.RequestDTO.CreateStaffRequest;
import com.example.TriageIQ.DTO.RequestDTO.LoginRequest;
import com.example.TriageIQ.DTO.RequestDTO.RegisterRequest;
import com.example.TriageIQ.DTO.RequestDTO.UpdateProfileRequest;
import com.example.TriageIQ.DTO.ResponseDTO.AuthResponse;
import com.example.TriageIQ.DTO.ResponseDTO.RegistrationResponse;
import com.example.TriageIQ.DTO.ResponseDTO.UserSummaryResponse;
import com.example.TriageIQ.Entity.Enum.Role;
import com.example.TriageIQ.Entity.User;

import java.util.List;

public interface UserService {
    RegistrationResponse register(RegisterRequest request);

    RegistrationResponse verifyEmail(String token);

    User createStaff(CreateStaffRequest request, Role role);

    RegistrationResponse bootstrapAdmin(RegisterRequest request, String providedSetupKey);

    boolean isSuperAdminSetupAvailable();

    AuthResponse login(LoginRequest request, Role expectedRole);

    void changePassword(Long userId, ChangePasswordRequest request);

    User createOrGetGoogleUser(String name, String email, String providerId);

    UserSummaryResponse getCurrentUserSummary(Long userId);

    UserSummaryResponse updateProfile(Long userId, UpdateProfileRequest request);

    List<UserSummaryResponse> getAgents(Long departmentId);

    List<UserSummaryResponse> getStaff(boolean includeAdmins, Long departmentId);

    void setEnabled(Long actorId, Long userId, boolean enabled);

    void assignDepartment(Long actorId, Long userId, Long departmentId);
}
