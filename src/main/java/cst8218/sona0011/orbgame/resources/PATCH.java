package cst8218.sona0011.orbgame.resources;

import jakarta.ws.rs.HttpMethod;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;
import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

/** Enables @PATCH on JAX-RS methods. */
@Target({METHOD})
@Retention(RUNTIME)
@HttpMethod("PATCH")
public @interface PATCH {}
