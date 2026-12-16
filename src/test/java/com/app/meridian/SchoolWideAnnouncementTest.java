package com.app.meridian;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import com.app.meridian.announcement.Announcement;
import com.app.meridian.announcement.AnnouncementEvents;
import com.app.meridian.announcement.AnnouncementRepository;
import com.app.meridian.announcement.dto.AnnouncementRequestDTO;
import com.app.meridian.announcement.services.DeleteAnnouncement;
import com.app.meridian.announcement.services.UpdateAnnouncement;
import com.app.meridian.announcement.utils.AnnouncementMapper;
import com.app.meridian.exceptions.ForbiddenException;
import com.app.meridian.security.UserPrincipal;
import com.app.meridian.user.enums.Role;
import com.app.meridian.utils.EntityResolver;

/**
 * Every branch can read a school-wide announcement (one with no branch), so loading it by id succeeds for a
 * branch admin. Only a superadmin may change or delete it.
 */
class SchoolWideAnnouncementTest {

    private final AnnouncementRepository repository = mock(AnnouncementRepository.class);
    private final AnnouncementEvents events = mock(AnnouncementEvents.class);
    private final DeleteAnnouncement delete = new DeleteAnnouncement(repository, events);
    private final UpdateAnnouncement update = new UpdateAnnouncement(mock(EntityResolver.class), repository, events,
            mock(AnnouncementMapper.class));

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void aBranchAdminCannotDeleteASchoolWideAnnouncement() {
        signIn(false, 3L);
        when(repository.findById(5L)).thenReturn(Optional.of(announcement(null)));

        assertThatThrownBy(() -> delete.delete(5L)).isInstanceOf(ForbiddenException.class);

        verify(repository, never()).delete(any(Announcement.class));
        verify(events, never()).broadcastDeleted(any(Announcement.class));
    }

    @Test
    void aBranchAdminCannotEditASchoolWideAnnouncement() {
        signIn(false, 3L);
        when(repository.findById(5L)).thenReturn(Optional.of(announcement(null)));

        assertThatThrownBy(() -> update.update(5L, new AnnouncementRequestDTO("Changed", null, null, null, null, null)))
                .isInstanceOf(ForbiddenException.class);

        verify(repository, never()).save(any(Announcement.class));
    }

    @Test
    void aSuperadminCanDeleteOneEvenWhileViewingABranch() {
        signIn(true, 3L);
        Announcement schoolWide = announcement(null);
        when(repository.findById(5L)).thenReturn(Optional.of(schoolWide));

        delete.delete(5L);

        verify(repository).delete(schoolWide);
        verify(events).broadcastDeleted(schoolWide);
    }

    @Test
    void aBranchAdminCanStillDeleteTheirOwnBranchsAnnouncement() {
        signIn(false, 3L);
        Announcement own = announcement(3L);
        when(repository.findById(5L)).thenReturn(Optional.of(own));

        delete.delete(5L);

        verify(repository).delete(own);
    }

    private Announcement announcement(Long branchId) {
        Announcement announcement = new Announcement();
        announcement.setBranchId(branchId);
        return announcement;
    }

    /** A superadmin's principal has the ADMIN role plus the SUPERADMIN authority, as the JWT filter builds it. */
    private void signIn(boolean superAdmin, long branchId) {
        var authorities = new ArrayList<SimpleGrantedAuthority>();
        authorities.add(new SimpleGrantedAuthority("ROLE_ADMIN"));
        if (superAdmin) {
            authorities.add(new SimpleGrantedAuthority("ROLE_SUPERADMIN"));
        }
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                new UserPrincipal(1L, "admin", "Admin", Role.ADMIN, branchId), null, authorities));
    }
}
