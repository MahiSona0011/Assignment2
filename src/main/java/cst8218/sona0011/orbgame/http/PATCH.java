package cst8218.sona0011.orbgame.http;

import jakarta.ws.rs.HttpMethod;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

/**
 * @PATCH — Marks a REST method that handles HTTP PATCH requests.
 *
 * In simple terms:
 * - Use this when a client wants to update just part of a resource,
 *   not replace the whole thing. (Example: change only xSpeed on an Orb.)
 *
 * Why we have our own:
 * - Some JAX-RS setups don’t include @PATCH out of the box, so we define it here.
 *
 * Things to remember:
 * - PATCH is usually *partial* and not guaranteed to be idempotent
 *   (calling it twice might not have the exact same effect).
 * - If you’re replacing the entire object, use PUT instead.
 */
@Target({METHOD})
@Retention(RUNTIME)
@HttpMethod("PATCH")
public @interface PATCH { }
