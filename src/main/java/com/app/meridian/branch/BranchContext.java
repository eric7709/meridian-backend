package com.app.meridian.branch;

import com.app.meridian.security.UserPrincipal;
import java.util.function.Supplier;
import org.springframework.security.core.context.SecurityContextHolder;

/** 0 = unrestricted (superadmin, login, startup); -1 = signed in without a branch, sees nothing. */
public class BranchContext implements Supplier<Long> {
    public static long current() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getPrincipal() instanceof UserPrincipal p ? p.branchId() : 0L;
    }
    public static class Self implements Supplier<Long> {
        @Override
        public Long get() {
            var auth = SecurityContextHolder.getContext().getAuthentication();
            return auth != null && auth.getPrincipal() instanceof UserPrincipal p ? p.id() : 0L;
        }
    }

    @Override
    public Long get() { return current(); }
}
