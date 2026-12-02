/** Purpose: UserRepository JPA adapter | Caller: Auth use cases | Deps: UserJpaRepository, EntityManager | Public API: save, findByUsername, findById | Side Effects: Postgres I/O. */
package com.allobank.splitbill.infrastructure.persistence.adapter;

import com.allobank.splitbill.domain.port.UserRepository;
import com.allobank.splitbill.infrastructure.persistence.entity.UserEntity;
import com.allobank.splitbill.infrastructure.persistence.jpa.UserJpaRepository;
import jakarta.persistence.EntityManager;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
public class UserRepositoryAdapter implements UserRepository {

    private final UserJpaRepository jpa;
    private final EntityManager em;

    public UserRepositoryAdapter(UserJpaRepository jpa, EntityManager em) {
        this.jpa = jpa;
        this.em = em;
    }

    @Override
    public UserAccount save(UserAccount user) {
        em.persist(new UserEntity(user.id(), user.username(), user.passwordHash(), user.createdAt()));
        em.flush();
        return user;
    }

    @Override
    public Optional<UserAccount> findByUsername(String username) {
        return jpa.findByUsername(username).map(UserRepositoryAdapter::toDomain);
    }

    @Override
    public Optional<UserAccount> findById(UUID id) {
        return jpa.findById(id).map(UserRepositoryAdapter::toDomain);
    }

    private static UserAccount toDomain(UserEntity e) {
        return new UserAccount(e.getId(), e.getUsername(), e.getPasswordHash(), e.getCreatedAt());
    }
}
