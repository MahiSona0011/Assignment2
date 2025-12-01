/*
 * OrbJpaController — Thin data-access/controller class for Orb entities.
 *
 * What this class does (in plain English):
 * - Wraps basic database operations for the Orb entity (create, read, update, delete).
 * - Manages its own transactions using a provided UserTransaction (begin/commit/rollback).
 * - Offers simple list/find/count helpers that the rest of the app can call.
 *
 * Where it comes from:
 * - This is the standard NetBeans JPA controller pattern. It’s fine to keep it as-is
 *   for Assignment 1 where we just need reliable CRUD around Orb.
 *
 * Notes:
 * - If something goes wrong during a write, we try to roll back and rethrow a clear exception.
 * - For reads, we keep things lightweight (open EM, run query, close EM).
 */

package cst8218.sona0011.orbgame;

import cst8218.sona0011.orbgame.entity.Orb;
import cst8218.sona0011.orbgame.exceptions.NonexistentEntityException;
import cst8218.sona0011.orbgame.exceptions.RollbackFailureException;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.io.Serializable;
import jakarta.persistence.Query;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;
import jakarta.transaction.UserTransaction;
import java.util.List;

/**
 * Controller/DAO for {@link Orb}. Handles transactions and basic CRUD.
 */
public class OrbJpaController implements Serializable {

    /**
     * Build the controller with the transaction manager and EM factory
     * that the app server (or bootstrap code) gives us.
     *
     * @param utx  app-managed transaction object (begin/commit/rollback)
     * @param emf  factory for creating EntityManager instances
     */
    public OrbJpaController(UserTransaction utx, EntityManagerFactory emf) {
        this.utx = utx;
        this.emf = emf;
    }

    private UserTransaction utx = null;
    private EntityManagerFactory emf = null;

    /**
     * Create a fresh EntityManager each time we need to talk to the DB.
     * Caller is responsible for closing it in a finally block.
     */
    public EntityManager getEntityManager() {
        return emf.createEntityManager();
    }

    /**
     * Insert a new Orb row.
     *
     * Flow:
     * - Begin a transaction, persist the entity, commit.
     * - On any failure, attempt rollback and rethrow an informative exception.
     *
     * @param orb the new Orb to persist
     * @throws RollbackFailureException if rollback itself fails
     * @throws Exception underlying JPA errors bubble up after rollback
     */
    public void create(Orb orb) throws RollbackFailureException, Exception {
        EntityManager em = null;
        try {
            utx.begin();
            em = getEntityManager();
            em.persist(orb);
            utx.commit();
        } catch (Exception ex) {
            try {
                utx.rollback();
            } catch (Exception re) {
                throw new RollbackFailureException("An error occurred attempting to roll back the transaction.", re);
            }
            throw ex;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /**
     * Update an existing Orb (merge semantics).
     *
     * Flow:
     * - Begin → merge → commit.
     * - If something fails, try rollback; if the entity no longer exists,
     *   throw a NonexistentEntityException with a clear message.
     *
     * @param orb detached Orb carrying new state
     * @throws NonexistentEntityException if the target id no longer exists
     * @throws RollbackFailureException   if rollback fails
     * @throws Exception                  other JPA/transaction errors
     */
    public void edit(Orb orb) throws NonexistentEntityException, RollbackFailureException, Exception {
        EntityManager em = null;
        try {
            utx.begin();
            em = getEntityManager();
            orb = em.merge(orb);
            utx.commit();
        } catch (Exception ex) {
            try {
                utx.rollback();
            } catch (Exception re) {
                throw new RollbackFailureException("An error occurred attempting to roll back the transaction.", re);
            }
            String msg = ex.getLocalizedMessage();
            if (msg == null || msg.length() == 0) {
                Long id = orb.getId();
                if (findOrb(id) == null) {
                    throw new NonexistentEntityException("The orb with id " + id + " no longer exists.");
                }
            }
            throw ex;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /**
     * Delete an Orb by id.
     *
     * Flow:
     * - Begin → getReference (cheap proxy to verify existence) → remove → commit.
     * - If the id isn’t found, throw NonexistentEntityException (404-like signal
     *   for the data layer). Rollback on failure.
     *
     * @param id primary key of the Orb to remove
     * @throws NonexistentEntityException if no Orb exists with that id
     * @throws RollbackFailureException   if rollback fails
     * @throws Exception                  other JPA/transaction errors
     */
    public void destroy(Long id) throws NonexistentEntityException, RollbackFailureException, Exception {
        EntityManager em = null;
        try {
            utx.begin();
            em = getEntityManager();
            Orb orb;
            try {
                orb = em.getReference(Orb.class, id);
                orb.getId(); // force entity access to confirm existence
            } catch (EntityNotFoundException enfe) {
                throw new NonexistentEntityException("The orb with id " + id + " no longer exists.", enfe);
            }
            em.remove(orb);
            utx.commit();
        } catch (Exception ex) {
            try {
                utx.rollback();
            } catch (Exception re) {
                throw new RollbackFailureException("An error occurred attempting to roll back the transaction.", re);
            }
            throw ex;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /**
     * Fetch all Orbs (no paging).
     *
     * @return list of all Orb rows (may be empty, never null)
     */
    public List<Orb> findOrbEntities() {
        return findOrbEntities(true, -1, -1);
    }

    /**
     * Fetch Orbs with simple paging.
     *
     * @param maxResults  how many rows to return
     * @param firstResult zero-based offset into the result set
     * @return a page of Orb rows
     */
    public List<Orb> findOrbEntities(int maxResults, int firstResult) {
        return findOrbEntities(false, maxResults, firstResult);
    }

    /**
     * Internal list helper that does the actual CriteriaQuery work and applies
     * optional paging when requested.
     *
     * @param all         if true, ignore paging and return everything
     * @param maxResults  page size (ignored when all == true)
     * @param firstResult starting offset (ignored when all == true)
     * @return list of Orbs
     */
    private List<Orb> findOrbEntities(boolean all, int maxResults, int firstResult) {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            cq.select(cq.from(Orb.class));
            Query q = em.createQuery(cq);
            if (!all) {
                q.setMaxResults(maxResults);
                q.setFirstResult(firstResult);
            }
            return q.getResultList();
        } finally {
            em.close();
        }
    }

    /**
     * Find one Orb by primary key.
     *
     * @param id primary key
     * @return the Orb if found, otherwise null
     */
    public Orb findOrb(Long id) {
        EntityManager em = getEntityManager();
        try {
            return em.find(Orb.class, id);
        } finally {
            em.close();
        }
    }

    /**
     * Count how many Orbs exist (SELECT COUNT(*)).
     *
     * @return total number of rows for Orb
     */
    public int getOrbCount() {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            Root<Orb> rt = cq.from(Orb.class);
            cq.select(em.getCriteriaBuilder().count(rt));
            Query q = em.createQuery(cq);
            return ((Long) q.getSingleResult()).intValue();
        } finally {
            em.close();
        }
    }
}
