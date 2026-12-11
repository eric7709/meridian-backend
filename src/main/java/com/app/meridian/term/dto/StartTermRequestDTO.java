package com.app.meridian.term.dto;

/** {@code newSession} is only needed (and only accepted) when the next term opens a new session. */
public record StartTermRequestDTO(NewSessionDTO newSession) {
}
