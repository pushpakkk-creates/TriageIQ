package com.example.TriageIQ.Service.UserService;

import com.example.TriageIQ.DTO.RequestDTO.RegisterRequest;
import com.example.TriageIQ.Entity.Enum.Role;
import com.example.TriageIQ.Entity.User;
import com.example.TriageIQ.Repository.DepartmentRepository;
import com.example.TriageIQ.Repository.TicketCategoryRepository;
import com.example.TriageIQ.Repository.TicketRepository;
import com.example.TriageIQ.Repository.UserRepository;
import com.example.TriageIQ.Security.JwtService;
import com.example.TriageIQ.Security.LoginAttemptService;
import com.example.TriageIQ.Service.EmailService.EmailService;
import jakarta.persistence.EntityExistsException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceSuperAdminTest {
    @Mock private UserRepository userRepository;
    @Mock private DepartmentRepository departmentRepository;
    @Mock private TicketCategoryRepository categoryRepository;
    @Mock private TicketRepository ticketRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtService jwtService;
    @Mock private AuthenticationManager authenticationManager;
    @Mock private EmailService emailService;
    @Mock private LoginAttemptService loginAttemptService;

    @InjectMocks private UserServiceImpl userService;

    @BeforeEach
    void configureBootstrapKey() {
        ReflectionTestUtils.setField(userService, "adminBootstrapKey", "a-valid-bootstrap-key-123");
    }

    @Test
    void setupIsAvailableOnlyBeforeAnyAdminExists() {
        when(userRepository.findByRole(Role.ADMIN)).thenReturn(List.of());
        assertTrue(userService.isSuperAdminSetupAvailable());

        when(userRepository.findByRole(Role.ADMIN)).thenReturn(List.of(User.builder().id(10L).role(Role.ADMIN).build()));
        assertFalse(userService.isSuperAdminSetupAvailable());
    }

    @Test
    void firstSetupCreatesOneMarkedSuperAdmin() {
        when(userRepository.findByRole(Role.ADMIN)).thenReturn(List.of());
        when(userRepository.existsByEmail("root@example.test")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("encoded-password");
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        userService.bootstrapAdmin(
                RegisterRequest.builder().name("Root Admin").email("root@example.test").password("password123").build(),
                "a-valid-bootstrap-key-123");

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(saved.capture());
        assertEquals(Role.ADMIN, saved.getValue().getRole());
        assertEquals("SUPER_ADMIN", saved.getValue().getSuperAdminKey());
        assertTrue(saved.getValue().getEnabled());
    }

    @Test
    void setupRefusesWhenAnAdminAlreadyExists() {
        when(userRepository.findByRole(Role.ADMIN)).thenReturn(List.of(User.builder().id(10L).role(Role.ADMIN).build()));

        assertThrows(EntityExistsException.class, () -> userService.bootstrapAdmin(
                RegisterRequest.builder().name("Another Admin").email("another@example.test").password("password123").build(),
                "a-valid-bootstrap-key-123"));

        verify(userRepository, never()).saveAndFlush(any(User.class));
    }

    @Test
    void uniqueConstraintRaceIsReportedAsSetupAlreadyCompleted() {
        when(userRepository.findByRole(Role.ADMIN)).thenReturn(List.of());
        when(userRepository.existsByEmail("root@example.test")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("encoded-password");
        when(userRepository.saveAndFlush(any(User.class))).thenThrow(new DataIntegrityViolationException("unique key"));

        assertThrows(EntityExistsException.class, () -> userService.bootstrapAdmin(
                RegisterRequest.builder().name("Root Admin").email("root@example.test").password("password123").build(),
                "a-valid-bootstrap-key-123"));
    }

    @Test
    void superAdminCannotBeDeactivated() {
        User superAdmin = User.builder().id(1L).role(Role.ADMIN).enabled(true).build();
        when(userRepository.findById(1L)).thenReturn(Optional.of(superAdmin));
        when(userRepository.findBySuperAdminKey("SUPER_ADMIN")).thenReturn(Optional.of(superAdmin));

        assertThrows(IllegalStateException.class, () -> userService.setEnabled(1L, 1L, false));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void regularAdminCannotDeactivateAnotherAdmin() {
        User regularAdmin = User.builder().id(2L).role(Role.ADMIN).enabled(true).build();
        User superAdmin = User.builder().id(1L).role(Role.ADMIN).enabled(true).build();
        when(userRepository.findById(2L)).thenReturn(Optional.of(regularAdmin));
        when(userRepository.findBySuperAdminKey("SUPER_ADMIN")).thenReturn(Optional.of(superAdmin));

        assertThrows(IllegalStateException.class, () -> userService.setEnabled(2L, 2L, false));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void regularAdminCannotChangeSuperAdminDepartment() {
        User superAdmin = User.builder().id(1L).role(Role.ADMIN).build();
        when(userRepository.findById(1L)).thenReturn(Optional.of(superAdmin));
        when(userRepository.findBySuperAdminKey("SUPER_ADMIN")).thenReturn(Optional.of(superAdmin));

        assertThrows(AccessDeniedException.class, () -> userService.assignDepartment(2L, 1L, 10L));
        verify(departmentRepository, never()).findById(any());
        verify(userRepository, never()).save(any(User.class));
    }
}
