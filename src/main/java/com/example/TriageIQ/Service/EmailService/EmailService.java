package com.example.TriageIQ.Service.EmailService;

import com.example.TriageIQ.Entity.User;
import com.example.TriageIQ.Entity.Enum.Role;

public interface EmailService {
    void sendVerificationEmail(User user, String token);

    void sendTicketResolvedEmail(String customerEmail, String customerName, Long ticketId, String ticketSubject);

    void sendStaffInviteEmail(String email, String name, String temporaryPassword, Role role);
}
