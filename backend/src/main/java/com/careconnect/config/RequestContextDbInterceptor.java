package com.careconnect.config;

import com.careconnect.security.AuthUser;
import jakarta.persistence.EntityManager;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Binds the authenticated principal's id, departmentId, and role to PostgreSQL transaction-local
 * settings (app.user_id, app.department_id, app.role) so RLS policies evaluate against the DB-loaded AuthUser.
 */
@Aspect
@Component
@Order(Ordered.LOWEST_PRECEDENCE)
public class RequestContextDbInterceptor {
    private static final Object TX_CONTEXT_SET = new Object();
    private final EntityManager em;

    public RequestContextDbInterceptor(EntityManager em) {
        this.em = em;
    }

    @Configuration
    @EnableTransactionManagement(order = Ordered.HIGHEST_PRECEDENCE + 10)
    static class TxOrderConfig {}

    @Around("@within(org.springframework.transaction.annotation.Transactional) || "
          + "@annotation(org.springframework.transaction.annotation.Transactional)")
    public Object bindDbContext(ProceedingJoinPoint pjp) throws Throwable {
        if (TransactionSynchronizationManager.isActualTransactionActive()
                && !TransactionSynchronizationManager.hasResource(TX_CONTEXT_SET)) {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getPrincipal() instanceof AuthUser me) {
                em.createNativeQuery(
                        "SELECT set_config('app.user_id', :uid, true), "
                                + "set_config('app.department_id', :dept, true), "
                                + "set_config('app.role', :role, true)")
                        .setParameter("uid", me.id().toString())
                        .setParameter("dept", me.departmentId() == null ? "" : me.departmentId().toString())
                        .setParameter("role", me.role().name())
                        .getSingleResult();
                TransactionSynchronizationManager.bindResource(TX_CONTEXT_SET, Boolean.TRUE);
                try {
                    return pjp.proceed();
                } finally {
                    TransactionSynchronizationManager.unbindResourceIfPossible(TX_CONTEXT_SET);
                }
            }
        }
        return pjp.proceed();
    }
}
