package com.mentalhealth.mentalhealth_backend.security;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Component;

/**
 * Signs a user out everywhere by deleting their login sessions (SPRING_SESSION rows).
 * Used when an admin suspends an account, so the person is logged out straight away
 * instead of when their session runs out.
 */
@Component
public class UserSessions {

    private final ObjectProvider<FindByIndexNameSessionRepository<? extends Session>> sessions;

    public UserSessions(ObjectProvider<FindByIndexNameSessionRepository<? extends Session>> sessions) {
        this.sessions = sessions;
    }

    /** @return how many sessions were ended */
    public int endAllFor(String username) {
        FindByIndexNameSessionRepository<? extends Session> repo = sessions.getIfAvailable();
        if (repo == null) {
            return 0;
        }
        var ids = repo.findByPrincipalName(username).keySet();
        ids.forEach(repo::deleteById);
        return ids.size();
    }
}
