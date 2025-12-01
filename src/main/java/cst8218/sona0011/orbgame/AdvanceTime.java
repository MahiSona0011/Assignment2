package cst8218.sona0011.orbgame;

import cst8218.sona0011.orbgame.entity.Orb;
import jakarta.ejb.*;
import java.util.List;

/**
 * AdvanceTime — a tiny “game loop” that runs on the server.
 *
 * Human version:
 * - This bean starts automatically with the app and, once per second,
 *   moves every Orb one step forward (bounce/decay), then saves the result.
 *
 * Why @Singleton @Startup?
 * - @Singleton: only one instance exists, which is exactly what we want
 *   for a global tick.
 * - @Startup: the bean is created when the app boots, so the timer
 *   begins without anyone having to click a page first.
 *
 * Notes:
 * - We keep the timer non-persistent so it won’t try to survive server restarts.
 * - If the number of orbs grows large, consider batching or doing updates
 *   in chunks to keep each tick fast.
 */
@Singleton @Startup
public class AdvanceTime {

    @EJB
    private OrbFacade orbFacade;

    /**
     * Runs once every second and advances the simulation.
     *
     * What it does:
     * - Load all orbs.
     * - For each orb, call timeStep() (handles move + wall bounces + decay).
     * - Save the updated state back to the database.
     *
     * Timer details:
     * - @Schedule(hour="*", minute="*", second="*", persistent=false)
     *   means “fire every second” and don’t store the timer across restarts.
     */
    @Schedule(hour="*", minute="*", second="*", persistent=false)
    public void simulateTimeStep() {
        List<Orb> orbs = orbFacade.findAll();
        for (Orb o : orbs) {
            o.timeStep();        // physics: move, bounce, decay
            orbFacade.edit(o);   // persist the new state
        }
    }
}
