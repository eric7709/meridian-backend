package com.app.meridian.security;

import java.io.IOException;
import java.util.List;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.app.meridian.user.enums.Role;

import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

/** Verifies Bearer tokens and populates the security context; never blocks by itself. */
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String HEADER = "Authorization";
    private static final String PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final UserBranchLookup userBranchLookup;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HEADER);
        if (header != null && header.startsWith(PREFIX)) {
            Claims claims = jwtService.parse(header.substring(PREFIX.length()).trim());
            if (claims != null) {
                Role role = Role.valueOf(claims.get("role", String.class));
                boolean superAdmin = role == Role.SUPERADMIN;
                Number own = claims.get("branchId", Number.class);
                long branchId = own == null ? -1 : own.longValue();
                if (superAdmin) {
                    // Only a superadmin may choose a branch; the header is ignored for everyone else.
                    String chosen = request.getHeader("X-Branch-Id");
                    branchId = chosen != null && chosen.matches("[1-9][0-9]{0,17}") ? Long.parseLong(chosen) : 0;
                } else {
                    // The token's branch is a snapshot from sign-in; after a transfer the database is right.
                    branchId = userBranchLookup.current(Long.valueOf(claims.getSubject()), branchId);
                }
                // A superadmin passes every ADMIN check, plus SUPERADMIN ones.
                UserPrincipal principal = new UserPrincipal(
                        Long.valueOf(claims.getSubject()),
                        claims.get("identifier", String.class),
                        claims.get("fullName", String.class),
                        superAdmin ? Role.ADMIN : role, branchId);
                var authority = new java.util.ArrayList<SimpleGrantedAuthority>();
                authority.add(new SimpleGrantedAuthority("ROLE_" + principal.role().name()));
                if (superAdmin) authority.add(new SimpleGrantedAuthority("ROLE_SUPERADMIN"));
                var authentication = new UsernamePasswordAuthenticationToken(principal, null, authority);
                SecurityContextHolder.getContext().setAuthentication(authentication);
            }
        }
        chain.doFilter(request, response);
    }
}
