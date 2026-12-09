package com.example.TriageIQ.Controller;

import com.example.TriageIQ.DTO.RequestDTO.CreateStaffRequest;
import com.example.TriageIQ.DTO.ResponseDTO.UserSummaryResponse;
import com.example.TriageIQ.Entity.Enum.Role;
import com.example.TriageIQ.Security.CurrentUserProvider;
import com.example.TriageIQ.Service.DepartmentService.DepartmentService;
import com.example.TriageIQ.Service.TicketCategoryService.TicketCategoryService;
import com.example.TriageIQ.Service.TicketClassificationService.TicketClassificationService;
import com.example.TriageIQ.Service.TicketService.TicketService;
import com.example.TriageIQ.Service.UserService.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminControllerSuperAdminTest {
    @Mock private UserService userService;
    @Mock private DepartmentService departmentService;
    @Mock private TicketCategoryService categoryService;
    @Mock private TicketService ticketService;
    @Mock private TicketClassificationService classificationService;
    @Mock private CurrentUserProvider currentUserProvider;

    @InjectMocks private AdminController controller;

    @Test
    void superAdminCanCreateRegularAdmin() {
        when(currentUserProvider.getCurrentUserId()).thenReturn(1L);
        when(userService.getStaff(true, null)).thenReturn(List.of(
                UserSummaryResponse.builder().id(1L).role(Role.ADMIN).bootstrapAdmin(true).build()));

        controller.createAdmin(CreateStaffRequest.builder().name("Admin").email("admin@example.test")
                .departmentId(10L).categoryId(20L).build());

        verify(userService).createStaff(any(CreateStaffRequest.class), eq(Role.ADMIN));
    }

    @Test
    void regularAdminCannotCreateAnotherAdmin() {
        when(currentUserProvider.getCurrentUserId()).thenReturn(2L);
        when(userService.getStaff(true, null)).thenReturn(List.of(
                UserSummaryResponse.builder().id(1L).role(Role.ADMIN).bootstrapAdmin(true).build(),
                UserSummaryResponse.builder().id(2L).role(Role.ADMIN).bootstrapAdmin(false).build()));

        assertThrows(AccessDeniedException.class, () -> controller.createAdmin(
                CreateStaffRequest.builder().name("Admin").email("admin@example.test")
                        .departmentId(10L).categoryId(20L).build()));

        verify(userService, never()).createStaff(any(CreateStaffRequest.class), any(Role.class));
    }
}
