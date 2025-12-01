/*
 * Orb.java — JPA entity for the Bouncing Orb game (Assignment 1)
 *
 * What this class represents:
 * - One moving ball (“orb”) inside a rectangular play area. It moves each tick,
 *   bounces off walls, and slows down a tiny bit on every bounce.
 *
 * How it fits into the app:
 * - For A1, we store and update the orb’s state in the database and expose it
 *   through JSF/REST. The visual canvas comes later (A2).
 *
 * Design choices in simple words:
 * - We use wrapper types like Integer so fields can be null in REST payloads
 *   (handy for PATCH where you only send fields you want to change).
 * - A few constants define the world size, default size/speed, and max limits.
 * - timeStep() is the “one tick” update: move, detect wall hits, bounce, and
 *   trim speed by 1 pixel on each bounce (DECAY_RATE).
 * - Bean Validation keeps values in sensible ranges; we also clamp in code.
 */

package cst8218.sona0011.orbgame.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Transient;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.io.Serializable;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

@Entity
public class Orb implements Serializable {

    private static final long serialVersionUID = 1L;

    /* ===== World/game constants you can tune later ===== */
    public static final int X_MAX        = 800;   // canvas width (px)
    public static final int Y_MAX        = 600;   // canvas height (px)
    public static final int SIZE_MAX     = 50;    // biggest diameter (px)
    public static final int INITIAL_SIZE = 20;    // default diameter (px)
    public static final int MAX_SPEED    = 10;    // max px/tick per axis
    public static final int DECAY_RATE   = 1;     // speed lost on each bounce

    /* ========================== Persistent fields ========================== */

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** X position (top-left of the orb’s bounding box). */
    @Min(0) @Max(X_MAX)
    private Integer x;

    /** Y position (top-left of the orb’s bounding box). */
    @Min(0) @Max(Y_MAX)
    private Integer y;

    /** Horizontal speed in pixels per tick (negative = left, positive = right). */
    private Integer xSpeed;

    /** Vertical speed in pixels per tick (negative = up, positive = down). */
    private Integer ySpeed;

    /** Orb diameter in pixels. */
    @Min(1) @Max(SIZE_MAX)
    private Integer size;

    /* ====================== Non-persistent helpers ======================== */

    @Transient
    private final ThreadLocalRandom rng = ThreadLocalRandom.current();

    /* ============================ Constructors ============================ */

    public Orb() {
        // Empty on purpose. Defaults are finalized right before first save.
    }

    public Orb(Integer x, Integer y, Integer xSpeed, Integer ySpeed, Integer size) {
        this.x = x;
        this.y = y;
        this.xSpeed = xSpeed;
        this.ySpeed = ySpeed;
        this.size = size;
        clampAll(); // keep everything legal right away
    }

    /* =========================== Lifecycle hook =========================== */

    /**
     * Sets sensible defaults the first time we persist this orb.
     * - size → INITIAL_SIZE (and clamped to legal range)
     * - x,y → roughly centered (respecting current size)
     * - xSpeed,ySpeed → random speed magnitudes, possibly negative
     *
     * Why: if a client sends a partial/empty payload, we still end up
     * with a valid, usable orb in the database.
     */
    @PrePersist
    public void applyDefaultsOnPersist() {
        if (size == null) size = INITIAL_SIZE;
        size = clamp(size, 1, SIZE_MAX);

        if (x == null) x = X_MAX / 2 - size / 2;
        if (y == null) y = Y_MAX / 2 - size / 2;

        if (xSpeed == null) xSpeed = randomSpeed();
        if (ySpeed == null) ySpeed = randomSpeed();

        clampAll();
    }

    /**
     * Picks a random speed magnitude in [0..MAX_SPEED] and randomly flips the sign.
     * Returns 0 sometimes so an axis can legitimately stop.
     */
    private int randomSpeed() {
        int mag = rng.nextInt(0, MAX_SPEED + 1); // inclusive upper bound
        if (mag == 0) return 0;
        return rng.nextBoolean() ? mag : -mag;
    }

    /* =========================== Game simulation ========================== */

    /**
     * Do one “tick” of movement:
     * 1) Move by current xSpeed/ySpeed.
     * 2) If we hit a left/right wall, snap to the wall, flip xSpeed, and shave off DECAY_RATE.
     * 3) If we hit a top/bottom wall, snap to the wall, flip ySpeed, and shave off DECAY_RATE.
     * 4) Clamp everything to valid ranges.
     *
     * If some fields are null (e.g., created via a partial REST payload),
     * we fill in safe defaults first so the physics logic always works.
     */
    public void timeStep() {
        if (x == null || y == null || xSpeed == null || ySpeed == null || size == null) {
            // Be forgiving with partially-initialized orbs.
            applyDefaultsOnPersist();
        }

        // 1) Move
        x += xSpeed;
        y += ySpeed;

        // 2) Bounce on vertical walls (affects X / xSpeed)
        int rightWall = X_MAX - size;
        if (x <= 0 && xSpeed < 0) {
            x = 0;
            xSpeed = bounceWithDecay(xSpeed);
        } else if (x >= rightWall && xSpeed > 0) {
            x = rightWall;
            xSpeed = bounceWithDecay(xSpeed);
        }

        // 3) Bounce on horizontal walls (affects Y / ySpeed)
        int bottomWall = Y_MAX - size;
        if (y <= 0 && ySpeed < 0) {
            y = 0;
            ySpeed = bounceWithDecay(ySpeed);
        } else if (y >= bottomWall && ySpeed > 0) {
            y = bottomWall;
            ySpeed = bounceWithDecay(ySpeed);
        }

        // 4) Final clamp
        clampAll();
    }

    /**
     * Flip direction and reduce the speed magnitude by DECAY_RATE (never below 0).
     * If the magnitude hits 0, movement on that axis stops after the bounce.
     */
    private int bounceWithDecay(int velocity) {
        int mag = Math.abs(velocity);
        int newMag = Math.max(0, mag - DECAY_RATE);
        return (velocity > 0 ? -newMag : newMag);
    }

    /* ============================ Utilities =============================== */

    /** Clamp a value into the inclusive range [lo, hi]. */
    private static int clamp(int value, int lo, int hi) {
        return Math.max(lo, Math.min(hi, value));
    }

    /**
     * Make sure size, position, and speeds stay within allowed limits.
     * - size → [1..SIZE_MAX]
     * - x,y   → within the playable rectangle given the current size
     * - speeds→ capped to [-MAX_SPEED..MAX_SPEED]
     */
    public void clampAll() {
        if (size != null) size = clamp(size, 1, SIZE_MAX);
        if (x != null && size != null) x = clamp(x, 0, X_MAX - size);
        if (y != null && size != null) y = clamp(y, 0, Y_MAX - size);
        if (xSpeed != null) xSpeed = clamp(xSpeed, -MAX_SPEED, MAX_SPEED);
        if (ySpeed != null) ySpeed = clamp(ySpeed, -MAX_SPEED, MAX_SPEED);
    }

    /* ===================== Getters / Setters (all) ======================== */

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Integer getX() { return x; }
    /** Also clamps after setting so the orb never drifts out of bounds. */
    public void setX(Integer x) { this.x = x; clampAll(); }

    public Integer getY() { return y; }
    /** Also clamps after setting so the orb never drifts out of bounds. */
    public void setY(Integer y) { this.y = y; clampAll(); }

    public Integer getXSpeed() { return xSpeed; }
    /** Capped to [-MAX_SPEED..MAX_SPEED] so physics stays stable. */
    public void setXSpeed(Integer xSpeed) { this.xSpeed = xSpeed; clampAll(); }

    public Integer getYSpeed() { return ySpeed; }
    /** Capped to [-MAX_SPEED..MAX_SPEED] so physics stays stable. */
    public void setYSpeed(Integer ySpeed) { this.ySpeed = ySpeed; clampAll(); }

    public Integer getSize() { return size; }
    /** Clamped to [1..SIZE_MAX] and position is rechecked against new size. */
    public void setSize(Integer size) { this.size = size; clampAll(); }

    /* =================== equals/hashCode/toString by id =================== */

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Orb other = (Orb) o;
        // Entities are equal if they share the same non-null id
        return id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return id != null ? id.hashCode() : 0;
    }

    @Override
    public String toString() {
        return "Orb{id=" + id +
               ", x=" + x + ", y=" + y +
               ", xSpeed=" + xSpeed + ", ySpeed=" + ySpeed +
               ", size=" + size + "}";
    }
}
