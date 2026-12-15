package com.towerofhanoi;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * HanoiApplication is the single entry point that starts the whole
 * backend. Running this class's main() method starts an embedded web
 * server (Tomcat, bundled automatically by Spring Boot) and wires up
 * every class annotated with @RestController - in this project, that
 * is GameController in the com.towerofhanoi.web package.
 *
 * @SpringBootApplication is Spring Boot's "do the standard setup for
 * me" annotation. It quietly does three things so we do not have to
 * write them by hand:
 *   1. Scans this package and every sub-package (com.towerofhanoi.*)
 *      for classes Spring needs to know about, such as GameController.
 *   2. Auto-configures sensible defaults for whatever dependencies are
 *      on the classpath - because spring-boot-starter-webmvc is a
 *      dependency, this automatically sets up an embedded web server
 *      and JSON conversion, with no manual configuration needed.
 *   3. Marks this as a normal, stand-alone Spring "application context" -
 *      the container that creates and manages our few Spring-aware
 *      objects, such as GameController.
 *
 * None of our actual Tower of Hanoi logic lives here. This class's only
 * job is to start the server; GameBoard, GameEngine, and HanoiSolver
 * (all in com.towerofhanoi.dsa) do the real work, completely unaware
 * that Spring Boot even exists.
 */
@SpringBootApplication
public class HanoiApplication {

	public static void main(String[] args) {
		SpringApplication.run(HanoiApplication.class, args);
	}

}
