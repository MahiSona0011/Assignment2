package cst8218.sona0011.orbgame.resources;

import cst8218.sona0011.orbgame.OrbFacade;
import cst8218.sona0011.orbgame.entity.Orb;
import jakarta.ejb.EJB;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.*;

import java.net.URI;
import java.util.List;
import java.util.Map;

/**
 * OrbResource — REST API for managing Orb entities used by the Bouncing Orb game.
 *
 * Role in the app:
 * - Provides CRUD endpoints so tools, tests, and the UI can create, read,
 *   update, and delete orbs stored in the database.
 * - Applies simple validation and sensible defaults so client code can be minimal.
 *
 * Endpoints:
 * - GET /resources/orbs            → list all orbs
 * - GET /resources/orbs/{id}       → fetch one orb
 * - GET /resources/orbs/count      → total count (text or JSON)
 * - POST /resources/orbs           → create new orb
 * - PUT /resources/orbs/{id}       → full replace (id path param authoritative)
 * - PATCH /resources/orbs/{id}     → partial update (only non-null fields)
 * - DELETE /resources/orbs/{id}    → remove an orb
 *
 * Notes:
 * - Produces/consumes JSON and XML for interoperability with NetBeans/clients.
 * - Uses OrbFacade (EJB) for persistence operations.
 */
@Path("orbs")
@Produces({ MediaType.APPLICATION_JSON, MediaType.APPLICATION_XML })
@Consumes({ MediaType.APPLICATION_JSON, MediaType.APPLICATION_XML })
public class OrbResource {

    @EJB
    private OrbFacade facade;

    // ----------------------------
    // GET (collection + item)
    // ----------------------------

    /**
     * GET /resources/orbs — Returns all orbs currently stored.
     *
     * Why:
     * - Useful for listing in admin tools, debugging, or refreshing a UI table.
     *
     * @return 200 OK with a JSON/XML array of Orb objects (possibly empty)
     */
    @GET
    public Response list() {
        List<Orb> all = facade.findAll();
        return Response.ok(all).build();
    }

    /**
     * GET /resources/orbs/{id} — Fetch one orb by its database id.
     *
     * Behavior:
     * - Looks up the entity by id and returns 404 if it doesn’t exist.
     *
     * @param id database identifier of the Orb to fetch
     * @return 200 OK with Orb if found; 404 Not Found otherwise
     */
    @GET
    @Path("{id}")
    public Response find(@PathParam("id") Long id) {
        Orb o = facade.find(id);
        if (o == null) return Response.status(Response.Status.NOT_FOUND).build();
        return Response.ok(o).build();
    }

    // ----------------------------
    // COUNT in two representations
    // ----------------------------

    /**
     * GET /resources/orbs/count (text/plain) — Returns the total number of orbs as plain text.
     *
     * When to use:
     * - Shell scripts or quick probes where a simple integer is easiest to parse.
     *
     * @return a stringified integer such as "5"
     */
    @GET
    @Path("count")
    @Produces(MediaType.TEXT_PLAIN)
    public String countText() {
        return String.valueOf(facade.count());
    }

    /**
     * GET /resources/orbs/count (application/json) — Returns the total number of orbs as JSON.
     *
     * When to use:
     * - Front-end code that prefers a key/value payload like {"count": 5}.
     *
     * @return map with a single entry "count": N
     */
    @GET
    @Path("count")
    @Produces(MediaType.APPLICATION_JSON)
    public Map<String, Integer> countJson() {
        return Map.of("count", facade.count());
    }

    // ----------------------------
    // POST (create)
    // ----------------------------

    /**
     * POST /resources/orbs — Creates a new orb.
     *
     * Rules:
     * - Request body must be present and MUST NOT include an id (server assigns it).
     * - Any missing fields are filled with safe defaults (size, position, speeds).
     *
     * Responses:
     * - 201 Created with Location header pointing to /resources/orbs/{id} and the created entity.
     * - 400 Bad Request if body missing or id provided.
     *
     * @param body incoming Orb payload (without id)
     * @param uri  injected UriInfo used to build the Location of the new resource
     * @return HTTP 201 with entity + Location, or 400 on invalid input
     */
    @POST
    public Response create(Orb body, @Context UriInfo uri) {
        if (body == null) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("Body required").build();
        }
        if (body.getId() != null) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("POST must NOT include id").build();
        }

        applyDefaultsIfMissing(body);
        facade.create(body); // id gets assigned

        URI loc = uri.getAbsolutePathBuilder().path(String.valueOf(body.getId())).build();
        return Response.created(loc).entity(body).build();
    }

    // ----------------------------
    // PUT (full replace by id)
    // ----------------------------

    /**
     * PUT /resources/orbs/{id} — Fully replaces the orb at the given id.
     *
     * Rules:
     * - 404 if the target id does not exist.
     * - 400 if body is missing or if body.id is present and does not match the URL id.
     * - Missing fields are replaced with safe defaults; values are clamped to valid ranges.
     *
     * Response:
     * - 204 No Content on success (replacement persisted).
     *
     * @param id   target id in the URL (authoritative id)
     * @param body replacement state; body.id must be null or equal to {id}
     * @return 204 on success; 400/404 on errors
     */
    @PUT
    @Path("{id}")
    public Response replace(@PathParam("id") Long id, Orb body) {
        Orb existing = facade.find(id);
        if (existing == null) return Response.status(Response.Status.NOT_FOUND).build();
        if (body == null) return Response.status(Response.Status.BAD_REQUEST).entity("Body required").build();

        if (body.getId() != null && !body.getId().equals(id)) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("Body id must be null or match URL id").build();
        }

        // Build a fresh replacement with sensible defaults
        Orb replacement = new Orb();
        replacement.setId(id);
        replacement.setSize( coalesce(body.getSize(),   Orb.INITIAL_SIZE) );
        replacement.setX(    coalesce(body.getX(),      0) );
        replacement.setY(    coalesce(body.getY(),      0) );
        replacement.setXSpeed(coalesce(body.getXSpeed(), randomSpeed()));
        replacement.setYSpeed(coalesce(body.getYSpeed(), randomSpeed()));

        clampToValidRanges(replacement);
        facade.edit(replacement);
        return Response.noContent().build();
    }

    /**
     * PUT /resources/orbs — Explicitly not allowed at the collection root.
     *
     * Why:
     * - Full-replace semantics require a specific resource id; use /orbs/{id}.
     *
     * @return 405 Method Not Allowed
     */
    @PUT
    public Response putRootNotAllowed() {
        return Response.status(Response.Status.METHOD_NOT_ALLOWED).build();
    }

    // ----------------------------
    // PATCH (partial update by id)
    // ----------------------------

    /**
     * PATCH /resources/orbs/{id} — Partially updates an orb.
     *
     * Behavior:
     * - Only non-null fields in the request body are applied to the existing entity.
     * - body.id must be null or match the URL id.
     * - Values are clamped to valid ranges before saving.
     *
     * Responses:
     * - 200 OK with the updated entity on success.
     * - 404 if the id does not exist; 400 if body missing or id mismatch.
     *
     * @param id    target id
     * @param patch partial payload containing fields to change
     * @return updated Orb (200), or error status
     */
    @PATCH
    @Path("{id}")
    public Response patch(@PathParam("id") Long id, Orb patch) {
        Orb existing = facade.find(id);
        if (existing == null) return Response.status(Response.Status.NOT_FOUND).build();
        if (patch == null) return Response.status(Response.Status.BAD_REQUEST).entity("Body required").build();

        if (patch.getId() != null && !patch.getId().equals(id)) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("Body id must be null or match URL id").build();
        }

        if (patch.getSize()   != null) existing.setSize(patch.getSize());
        if (patch.getX()      != null) existing.setX(patch.getX());
        if (patch.getY()      != null) existing.setY(patch.getY());
        if (patch.getXSpeed() != null) existing.setXSpeed(patch.getXSpeed());
        if (patch.getYSpeed() != null) existing.setYSpeed(patch.getYSpeed());

        clampToValidRanges(existing);
        facade.edit(existing);
        return Response.ok(existing).build();
    }

    // ----------------------------
    // DELETE
    // ----------------------------

    /**
     * DELETE /resources/orbs/{id} — Removes an existing orb.
     *
     * Behavior:
     * - No body on success (204); 404 if the id does not exist.
     *
     * @param id id of the Orb to delete
     * @return 204 No Content if removed; 404 Not Found if missing
     */
    @DELETE
    @Path("{id}")
    public Response delete(@PathParam("id") Long id) {
        Orb existing = facade.find(id);
        if (existing == null) return Response.status(Response.Status.NOT_FOUND).build();
        facade.remove(existing);
        return Response.noContent().build();
    }

    // ----------------------------
    // Helpers
    // ----------------------------

    /**
     * Fills in sensible defaults for any null fields on a new Orb.
     *
     * Defaults:
     * - size := INITIAL_SIZE, position := (0,0), speeds := random magnitudes.
     * - Values are clamped to valid ranges afterward.
     *
     * @param o orb to mutate with default values where missing
     */
    private void applyDefaultsIfMissing(Orb o) {
        if (o.getSize()   == null) o.setSize(Orb.INITIAL_SIZE);
        if (o.getX()      == null) o.setX(0);
        if (o.getY()      == null) o.setY(0);
        if (o.getXSpeed() == null) o.setXSpeed(randomSpeed());
        if (o.getYSpeed() == null) o.setYSpeed(randomSpeed());
        clampToValidRanges(o);
    }

    /**
     * Ensures fields lie within documented bounds for size, position, and speeds.
     *
     * Notes:
     * - Position is clamped to the board extents (0..X_MAX / 0..Y_MAX).
     * - Speeds are treated here as non-negative magnitudes (0..MAX_SPEED).
     *
     * @param o orb to clamp
     */
    private void clampToValidRanges(Orb o) {
        if (o.getSize()    != null) o.setSize( clamp(o.getSize(), 1, Orb.SIZE_MAX) );
        if (o.getX()       != null) o.setX(    clamp(o.getX(),    0, Orb.X_MAX) );
        if (o.getY()       != null) o.setY(    clamp(o.getY(),    0, Orb.Y_MAX) );
        // Speeds are defined 0..MAX_SPEED here (positive only) since REST spec talked magnitudes
        if (o.getXSpeed()  != null) o.setXSpeed( clamp(o.getXSpeed(), 0, Orb.MAX_SPEED) );
        if (o.getYSpeed()  != null) o.setYSpeed( clamp(o.getYSpeed(), 0, Orb.MAX_SPEED) );
    }

    /**
     * Returns v clamped into [min, max].
     *
     * @param v   input value
     * @param min lower bound (inclusive)
     * @param max upper bound (inclusive)
     * @return clamped value within [min, max]
     */
    private Integer clamp(Integer v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    /**
     * Returns v if non-null; otherwise returns the provided fallback.
     *
     * @param v        possibly null value
     * @param fallback value to use when v is null
     * @return v or fallback
     */
    private Integer coalesce(Integer v, int fallback) {
        return (v != null) ? v : fallback;
    }

    /**
     * Generates a non-negative random speed magnitude within 0..MAX_SPEED.
     *
     * Use:
     * - Provides simple variability for new orbs when client omits speed.
     *
     * @return integer speed in the inclusive range [0, Orb.MAX_SPEED]
     */
    private int randomSpeed() {
        return (int) (Math.random() * (Orb.MAX_SPEED + 1)); // 0..MAX_SPEED inclusive
    }
}
