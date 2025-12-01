package cst8218.sona0011.orbgame.resources;

import jakarta.ws.rs.ApplicationPath;
import jakarta.ws.rs.core.Application;

/**
 * JAXRSApp — Boots the JAX-RS layer and sets the base URL for all REST endpoints.
 *
 * What this class does:
 * - By extending {@link Application} and adding {@link ApplicationPath @ApplicationPath("resources")},
 *   it activates JAX-RS and tells the server that every resource lives under
 *   the URI prefix <code>/resources</code>.
 *   Example: an endpoint annotated with <code>@Path("orbs")</code> will be served at
 *   <code>/resources/orbs</code>.
 */
@ApplicationPath("resources")
public class JAXRSApp extends Application { }
