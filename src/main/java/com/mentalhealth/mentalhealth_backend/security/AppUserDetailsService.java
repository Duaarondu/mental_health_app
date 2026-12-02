package com.mentalhealth.mentalhealth_backend.security;

import java.util.List;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import com.mentalhealth.mentalhealth_backend.model.User;
import com.mentalhealth.mentalhealth_backend.repository.UserRepository;

/**
 * Tells Spring Security how to find a user in the USER table by username.
 * Suspended accounts (USER.isActive = FALSE) come back "disabled", so Spring Security refuses to
 * sign them in. (AppUserPrincipal itself is unchanged: it is stored in existing login sessions.)
 */
@Service
public class AppUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public AppUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        return userRepository.findByUsername(username)
                .map(u -> u.isActiveAccount() ? new AppUserPrincipal(u) : suspended(u))
                .orElseThrow(() -> new UsernameNotFoundException("No user " + username));
    }

    private static UserDetails suspended(User u) {
        return org.springframework.security.core.userdetails.User.withUsername(u.getUsername())
                .password(u.getPasswordHash())
                .authorities(List.of())
                .disabled(true)
                .build();
    }
}
