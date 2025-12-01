/*
 * AbstractFacade<T> — tiny, generic helper for JPA CRUD.
 *
 * In human terms:
 * - This class wraps the boring boilerplate for create/read/update/delete,
 *   so each concrete *Facade (like OrbFacade) only needs to say which entity
 *   it manages and provide an EntityManager.
 *
 * How to use:
 * - Extend this class (e.g., `class OrbFacade extends AbstractFacade<Orb>`),
 *   pass your entity class to super(...), and implement getEntityManager().
 *
 * Why it’s useful:
 * - One place for common JPA patterns (CriteriaQuery for list/count, merge-then-remove, etc.).
 * - Keeps your concrete facades short and readable.
 */

package cst8218.sona0011.orbgame;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;
import java.util.List;

public abstract class AbstractFacade<T> {

    private final Class<T> entityClass;

    /**
     * Remember which entity type this facade manages.
     *
     * @param entityClass the JPA entity class, e.g., Orb.class
     */
    public AbstractFacade(Class<T> entityClass) {
        this.entityClass = entityClass;
    }

    /** Subclasses must return their injected EntityManager. */
    protected abstract EntityManager getEntityManager();

    /** Persist a brand-new entity (INSERT). */
    public void create(T entity) {
        getEntityManager().persist(entity);
    }

    /**
     * Update an existing entity (MERGE).
     * Use when you have a detached instance with changes to save.
     */
    public void edit(T entity) {
        getEntityManager().merge(entity);
    }

    /**
     * Delete an entity.
     * We merge first to make sure it's managed, then remove it.
     */
    public void remove(T entity) {
        getEntityManager().remove(getEntityManager().merge(entity));
    }

    /**
     * Find one row by primary key.
     *
     * @param id primary key value
     * @return the managed entity or null if not found
     */
    public T find(Object id) {
        return getEntityManager().find(entityClass, id);
    }

    /**
     * Return all rows for this entity type.
     * Handy for admin lists or small reference tables.
     */
    @SuppressWarnings({ "rawtypes", "unchecked" })
    public List<T> findAll() {
        CriteriaBuilder cb = getEntityManager().getCriteriaBuilder();
        CriteriaQuery cq = cb.createQuery();
        cq.select(cq.from(entityClass));
        return getEntityManager().createQuery(cq).getResultList();
    }

    /**
     * Return a page/range of rows.
     *
     * @param range two-element array: [startIndex, endIndex] (0-based, inclusive)
     * @return list of rows in the requested slice
     */
    @SuppressWarnings({ "rawtypes", "unchecked" })
    public List<T> findRange(int[] range) {
        CriteriaBuilder cb = getEntityManager().getCriteriaBuilder();
        CriteriaQuery cq = cb.createQuery();
        cq.select(cq.from(entityClass));
        Query q = getEntityManager().createQuery(cq);
        q.setMaxResults(range[1] - range[0] + 1);
        q.setFirstResult(range[0]);
        return q.getResultList();
    }

    /**
     * Count total rows (SELECT COUNT(*)).
     *
     * @return number of records for this entity
     */
    @SuppressWarnings({ "rawtypes", "unchecked" })
    public int count() {
        CriteriaBuilder cb = getEntityManager().getCriteriaBuilder();
        CriteriaQuery cq = cb.createQuery();
        Root<T> rt = cq.from(entityClass);
        cq.select(cb.count(rt));
        Query q = getEntityManager().createQuery(cq);
        return ((Long) q.getSingleResult()).intValue();
    }
}
