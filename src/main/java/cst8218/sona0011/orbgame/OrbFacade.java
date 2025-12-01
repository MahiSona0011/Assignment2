package cst8218.sona0011.orbgame;

import cst8218.sona0011.orbgame.entity.Orb;
import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

/**
 * OrbFacade — lightweight service/DAO for Orb entities.
 *
 * What this class does (in plain English):
 * - Provides simple CRUD access to the Orb table by reusing the generic
 *   logic in AbstractFacade<Orb>.
 * - Hides the JPA EntityManager behind a clean, game-friendly API so the
 *   rest of the app (REST resources, JSF, schedulers) can call it easily.
 *
 * Why it's an @Stateless bean:
 * - The container manages transactions and pooling for us, so each call is
 *   fast and thread-safe without storing any per-user state here.
 *
 * How it gets the EntityManager:
 * - @PersistenceContext injects an EntityManager tied to the persistence unit
 *   "my_persistence_unit" defined in persistence.xml.
 */
@Stateless
public class OrbFacade extends AbstractFacade<Orb> {

    @PersistenceContext(unitName = "my_persistence_unit")
    private EntityManager em;

    /**
     * Tells the generic AbstractFacade which entity type we manage (Orb).
     * Nothing fancy—just wiring the type so inherited methods (create, edit,
     * remove, find, findAll, count) work for Orb.
     */
    public OrbFacade() {
        super(Orb.class);
    }

    /**
     * Gives AbstractFacade access to the JPA EntityManager that the container
     * injected for this bean.
     *
     * @return the active EntityManager for this persistence context
     */
    @Override
    protected EntityManager getEntityManager() {
        return em;
    }
}
