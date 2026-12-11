package com.app.meridian.term.dto;

import java.time.LocalDate;

/** A new academic session typed in by the admin when the last term of a session has ended. */
public record NewSessionDTO(String label, LocalDate startDate, LocalDate endDate) {
}
