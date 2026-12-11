package com.app.meridian.branch;

import jakarta.persistence.EntityManager;
import java.util.Optional;
import org.springframework.data.jpa.repository.support.JpaEntityInformation;
import org.springframework.data.jpa.repository.support.SimpleJpaRepository;

/** Hibernate filters skip em.find, so load by id through a query to stop cross-branch access. */
public class ScopedRepository<T, ID> extends SimpleJpaRepository<T, ID> {
    private final JpaEntityInformation<T, ?> info;

    public ScopedRepository(JpaEntityInformation<T, ?> info, EntityManager em) {
        super(info, em);
        this.info = info;
    }

    @Override
    public Optional<T> findById(ID id) {
        return findOne((root, query, cb) -> cb.equal(root.get(info.getIdAttribute().getName()), id));
    }
}
