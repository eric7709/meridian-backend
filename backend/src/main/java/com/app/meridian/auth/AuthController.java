package com.app.meridian.auth;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.app.meridian.auth.dto.ChangePasswordRequestDTO;
import com.app.meridian.auth.services.ChangePasswordService;
import com.app.meridian.auth.dto.ForgotPasswordRequestDTO;
import com.app.meridian.auth.dto.ForgotPasswordResponseDTO;
import com.app.meridian.auth.dto.LoginRequestDTO;
import com.app.meridian.auth.dto.LoginResponseDTO;
import com.app.meridian.auth.dto.LogoutRequestDTO;
import com.app.meridian.auth.dto.RefreshTokenRequestDTO;
import com.app.meridian.auth.dto.ResetPasswordRequestDTO;
import com.app.meridian.auth.dto.TokenResponseDTO;
import com.app.meridian.auth.services.IssuedTokens;
import com.app.meridian.auth.services.LoginService;
import com.app.meridian.auth.services.LogoutService;
import com.app.meridian.auth.services.PasswordResetService;
import com.app.meridian.auth.services.TokenIssuer;
import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.user.dto.UserResponseDTO;
import com.app.meridian.user.services.GetCurrentUser;
import com.app.meridian.user.utils.UserMapper;

import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/meridian/auth")
public class AuthController {

    private final ChangePasswordService changePasswordService;
    private final LoginService loginService;
    private final TokenIssuer tokenIssuer;
    private final LogoutService logoutService;
    private final GetCurrentUser getCurrentUser;
    private final PasswordResetService passwordResetService;
    private final UserMapper userMapper;

    /** Returns an access token (30 min by default) plus a refresh token (14 days by default). */
    @PostMapping("/login")
    public LoginResponseDTO login(@RequestBody LoginRequestDTO request) {
        return loginService.login(request);
    }

    /** Exchanges a refresh token for a new pair. The refresh token presented is spent in the process. */
    @PostMapping("/refresh")
    public TokenResponseDTO refresh(@RequestBody RefreshTokenRequestDTO request) {
        IssuedTokens tokens = tokenIssuer.rotate(request == null ? null : request.refreshToken());
        return new TokenResponseDTO(tokens.accessToken(), tokens.refreshToken(), tokens.tokenType(),
                tokens.expiresInMinutes(), tokens.refreshExpiresInMinutes());
    }

    /** Revokes the refresh token in the body, or every session of the account when allDevices is true. */
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@RequestBody(required = false) LogoutRequestDTO request) {
        logoutService.logout(request);
    }

    @GetMapping("/me")
    public UserResponseDTO me() {
        return userMapper.toResponse(getCurrentUser.get());
    }

    /**
     * Always answers 202 with the same message, whether or not the address exists.
     *
     * <p>The account, when there is one, gets a mail whose link is
     * {@code meridian.auth.reset-link-base + "?token=…"} — the frontend reset page. While
     * {@code meridian.auth.expose-reset-token} is on, the same token and link come back in the body,
     * which is how an API-only setup (and the smoke test) finishes the flow without a mail server.
     */
    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ForgotPasswordResponseDTO forgotPassword(@RequestBody ForgotPasswordRequestDTO request) {
        return passwordResetService.request(request == null ? null : request.email());
    }

    /**
     * The second half of the flow: the frontend reads {@code ?token=…} off its own URL and posts it
     * here with the new password. 204 on success, 400 when the token is unknown, spent or expired
     * (or the password is too weak), and every session of the account is revoked.
     */
    /** Changes the password for the currently authenticated account. */
    @PostMapping("/change-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@RequestBody ChangePasswordRequestDTO request) {
        changePasswordService.change(request);
    }

    @PostMapping("/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@RequestBody ResetPasswordRequestDTO request) {
        if (request == null) {
            throw new BadRequestException("A reset token and a new password are required");
        }
        passwordResetService.reset(request.token(), request.newPassword());
    }
}
