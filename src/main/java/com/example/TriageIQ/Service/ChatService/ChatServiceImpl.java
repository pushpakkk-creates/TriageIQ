package com.example.TriageIQ.Service.ChatService;

import com.example.TriageIQ.DTO.RequestDTO.SendMessageRequest;
import com.example.TriageIQ.DTO.ResponseDTO.ChatMessageResponse;
import com.example.TriageIQ.DTO.ResponseDTO.UserSummaryResponse;
import com.example.TriageIQ.Entity.Enum.Role;
import com.example.TriageIQ.Entity.Enum.SenderType;
import com.example.TriageIQ.Entity.Ticket;
import com.example.TriageIQ.Entity.TicketMessage;
import com.example.TriageIQ.Entity.User;
import com.example.TriageIQ.Exception.ResourceNotFoundException;
import com.example.TriageIQ.Repository.TicketMessageRepository;
import com.example.TriageIQ.Repository.TicketRepository;
import com.example.TriageIQ.Repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class ChatServiceImpl implements ChatService{
    private final TicketMessageRepository messageRepository;
    private final TicketRepository ticketRepository;
    private final UserRepository userRepository;
    private final SimpMessagingTemplate messagingTemplate;

    private static final String TOPIC_PREFIX = "/topic/tickets/";

    @Override
    @Transactional
    public ChatMessageResponse sendMessage(
            Long ticketId, SendMessageRequest request, Long senderUserId, Role senderRole) {

        Ticket ticket = getTicketOrThrow(ticketId);

        User sender = userRepository.findById(senderUserId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "User not found: " + senderUserId));

        assertCanParticipate(ticket, senderUserId, senderRole);

        SenderType senderType = resolveSenderType(senderRole);

        TicketMessage message = TicketMessage.builder()
                .ticket(ticket)
                .sender(sender)
                .senderType(senderType)
                .content(request.getContent())
                .build();

        TicketMessage saved = messageRepository.save(message);

        ChatMessageResponse response = toResponse(saved);

        broadcast(ticketId, response);

        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ChatMessageResponse> getMessages(Long ticketId, Long requestingUserId, Role requestingUserRole) {
        Ticket ticket = getTicketOrThrow(ticketId);

        // Admins may inspect the customer-agent transcript, but sendMessage
        // continues to deny admin participation.
        if (requestingUserRole != Role.ADMIN) {
            assertCanParticipate(ticket, requestingUserId, requestingUserRole);
        }

        return messageRepository
                .findByTicketIdOrderBySentAtAsc(ticketId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public ChatMessageResponse postSystemMessage(Long ticketId, String content) {
        Ticket ticket = getTicketOrThrow(ticketId);

        TicketMessage message = TicketMessage.builder()
                .ticket(ticket)
                .sender(null)
                .senderType(SenderType.SYSTEM)
                .content(content)
                .build();

        TicketMessage saved = messageRepository.save(message);

        ChatMessageResponse response = toResponse(saved);

        broadcast(ticketId, response);

        return response;
    }

    private SenderType resolveSenderType(Role role) {
        return switch (role) {
            case CUSTOMER -> SenderType.CUSTOMER;
            case AGENT, ADMIN -> SenderType.AGENT;
        };
    }

    private void assertCanParticipate(Ticket ticket, Long userId, Role role) {
        boolean isOwner = ticket.getCustomer().getId().equals(userId);
        boolean isAssignedAgent = ticket.getAssignedAgent() != null
                && ticket.getAssignedAgent().getId().equals(userId);

        if (role == Role.ADMIN) {
            throw new IllegalArgumentException("Administrators do not participate in ticket chats");
        }
        if (role == Role.CUSTOMER && !isOwner) {
            throw new IllegalArgumentException("You do not have access to this ticket's chat");
        }
        if (role == Role.AGENT && !isAssignedAgent) {
            throw new IllegalArgumentException("You do not have access to this ticket's chat");
        }
        if (!ticket.isChatAccepted()) {
            throw new IllegalStateException("Ticket chat is available after the customer request is accepted");
        }
    }

    private void broadcast(Long ticketId, ChatMessageResponse response) {
        try {
            messagingTemplate.convertAndSend(TOPIC_PREFIX + ticketId, response);
        } catch (RuntimeException deliveryError) {
            // The database write is authoritative. A temporarily unavailable
            // WebSocket broker must not turn a saved reply/status event into a
            // failed REST request; clients can refresh to retrieve the message.
            log.warn("Could not broadcast ticket {} message; it remains available via the REST API",
                    ticketId, deliveryError);
        }
    }

    private Ticket getTicketOrThrow(Long ticketId) {
        return ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found: " + ticketId));
    }

    private ChatMessageResponse toResponse(TicketMessage message) {
        return ChatMessageResponse.builder()
                .id(message.getId())
                .ticketId(message.getTicket().getId())
                .sender(message.getSender() != null ? toUserSummary(message.getSender()) : null)
                .senderType(message.getSenderType())
                .content(message.getContent())
                .sentAt(message.getSentAt())
                .build();
    }

    private UserSummaryResponse toUserSummary(User user) {
        return UserSummaryResponse.builder()
                .id(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .role(user.getRole())
                .avatarUrl(user.getAvatarUrl())
                .build();
    }
}
