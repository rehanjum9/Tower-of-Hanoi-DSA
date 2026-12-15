package com.towerofhanoi.web;

/**
 * ErrorResponse is the plain JSON shape returned with HTTP 400 Bad
 * Request, when the data sent to the server is malformed rather than
 * just an illegal game move (see GameController's exception handler
 * for exactly which situations count as which).
 */
public class ErrorResponse {

    public String message;

    public ErrorResponse(String message) {
        this.message = message;
    }
}
