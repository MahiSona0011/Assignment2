package cst8218.sona0011.orbgame.resources;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.Response;

/**
 * JakartaEE10Resource — simple health-check/demo REST resource.
 *
 * Role in the app:
 * - Exposes a minimal GET endpoint so we can verify that the JAX-RS
 *   application is deployed and responding to requests.
 * - Useful as a quick “smoke test” before you start calling your real
 *   game endpoints (e.g., /resources/orbs).
 *
 */
@Path("jakartaee10")
public class JakartaEE10Resource {
    
    /**
     * GET /resources/jakartaee10 — lightweight “ping” endpoint.
     *
     * Why/when:
     * - Lets you or automated tools confirm that the REST layer is alive
     *   without touching the database or game logic.
     *
     * Response:
     * - 200 OK with a short plain-text body ("ping Jakarta EE").
     *
     * @return HTTP 200 response confirming the service is reachable
     */
    @GET
    public Response ping() {
        return Response
                .ok("ping Jakarta EE")
                .build();
    }
}
