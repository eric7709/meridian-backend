package com.app.meridian.config;

import java.time.LocalDate;
import java.time.ZoneId;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * The school's calendar, so "today" means today where the school is, not where the server is.
 *
 * <p>A register marked at 23:40 in Lagos must land on that Lagos day even when the JVM runs in UTC
 * (which is what a container does by default) — otherwise the late-morning and late-evening rolls
 * disagree and a student shows up absent for a day they were in class.
 */
@Component
public class SchoolCalendar {

    private final ZoneId zone;

    public SchoolCalendar(@Value("${meridian.timezone:Africa/Lagos}") String zone) {
        this.zone = ZoneId.of(zone);
    }

    public LocalDate today() {
        return LocalDate.now(zone);
    }

    public ZoneId zone() {
        return zone;
    }
}
