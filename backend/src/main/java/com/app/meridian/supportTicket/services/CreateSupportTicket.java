package com.app.meridian.supportTicket.services;

import com.app.meridian.supportTicket.SupportTicket;
import com.app.meridian.supportTicket.SupportTicketEvents;
import com.app.meridian.supportTicket.SupportTicketRepository;
import com.app.meridian.supportTicket.dto.SupportTicketRequestDTO;
import com.app.meridian.supportTicket.enums.TicketStatus;
import com.app.meridian.supportTicket.utils.SupportTicketMapper;
import com.app.meridian.user.User;
import com.app.meridian.utils.EntityResolver;
import com.app.meridian.utils.ValidationUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CreateSupportTicket {

    private final EntityResolver entityResolver;
    private final SupportTicketRepository supportTicketRepository;
    private final SupportTicketEvents supportTicketEvents;
    private final SupportTicketMapper supportTicketMapper;

    @Transactional
    public SupportTicket create(SupportTicketRequestDTO request) {
        ValidationUtils.requireNonNull(request, "Request body");
        ValidationUtils.requireNonBlank(request.issueType(), "issueType");
        ValidationUtils.requireNonBlank(request.message(), "message");

        // a ticket is always opened by the signed-in user; only an admin may file one for someone else
        Long caller = com.app.meridian.security.SecurityUtils.userId();
        Long ownerId = request.userId() == null ? caller : request.userId();
        if (!ownerId.equals(caller) && !com.app.meridian.security.SecurityUtils.isAdmin()) {
            throw new com.app.meridian.exceptions.ForbiddenException("You can only open tickets for yourself");
        }
        User user = entityResolver.resolveUser(ownerId);

        String issueType = request.issueType().trim();
        String subject = (request.subject() != null && !request.subject().isBlank())
                ? request.subject().trim()
                : issueType;

        SupportTicket entity = new SupportTicket();
        entity.setSubject(subject);
        entity.setIssueType(issueType);
        entity.setMessage(request.message().trim());
        entity.setStatus(TicketStatus.OPEN);
        entity.setUser(user);

        SupportTicket saved = supportTicketRepository.save(entity);
        supportTicketEvents.broadcastCreated(supportTicketMapper.toResponse(saved));
        return saved;
    }
}