package com.app.meridian.announcement.services;

import com.app.meridian.announcement.Announcement;
import com.app.meridian.exceptions.ForbiddenException;
import com.app.meridian.security.SecurityUtils;

/**
 * The branch filter lets every branch <em>read</em> a school-wide announcement (one with no branch), and
 * loading by id goes through that same filter. Without this check, anyone who can load it could also
 * edit or delete it, so a branch admin could change what every other branch sees.
 */
final class SchoolWideGuard {

    private SchoolWideGuard() {
    }

    static void requireCanChange(Announcement announcement) {
        if (announcement.isSchoolWide() && !SecurityUtils.isSuperAdmin()) {
            throw new ForbiddenException("This announcement is for every branch. Only a superadmin can change or delete it.");
        }
    }
}
