package com.app.meridian.auth.dto;

/**
 * @param message    always the same text, so it never reveals whether an address is registered
 * @param resetToken only filled when {@code meridian.auth.expose-reset-token} is on — that is, when
 *                   there is no mail server to read the token from
 * @param resetLink  the exact URL that was mailed (frontend page + {@code ?token=…}), filled under
 *                   the same flag so a developer can click straight through to the reset screen
 */
public record ForgotPasswordResponseDTO(String message, String resetToken, String resetLink) {
}
