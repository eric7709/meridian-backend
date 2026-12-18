package com.app.meridian.announcement.enums;

public enum AnnouncementAudience {
    ALL, STUDENT, TEACHER,
    /** Only the people listed in the announcement's recipients. */
    SPECIFIC,
    /** Students who hold a prefect post. */
    PREFECTS,
    /** Class captains and assistant class captains. */
    CLASS_CAPTAINS,
    /** Prefects, class captains and assistant class captains together. */
    STUDENT_LEADERS;
}
