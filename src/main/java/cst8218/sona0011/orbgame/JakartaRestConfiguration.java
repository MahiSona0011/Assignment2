package cst8218.SONA0011.orbgame;

import jakarta.ws.rs.ApplicationPath;
import jakarta.ws.rs.core.Application;

/**
 * JakartaRestConfiguration — simple switch that turns on our REST API
 * and sets its starting URL.
 *
 * In human terms:
 * - This class tells the app: “serve all REST endpoints under /resources”.
 * - So if a resource is annotated with @Path("orbs"), its full URL is
 *   /resources/orbs.
 *
 * That’s it — no extra code needed here. If you rename "resources",
 * all your REST URLs will change to match.
 */
@ApplicationPath("resources")
public class JakartaRestConfiguration extends Application { }
