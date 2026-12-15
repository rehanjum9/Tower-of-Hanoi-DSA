package com.towerofhanoi.web;

import com.towerofhanoi.dsa.Move;

/**
 * MoveData is the JSON-friendly twin of com.towerofhanoi.dsa.Move.
 *
 * We do not send Move objects directly to the browser, on purpose:
 * Move is a DSA class and should have no idea that JSON, HTTP, or
 * Spring Boot even exist (see the GameController class comment for why
 * this separation matters). MoveData's only job is to carry the same
 * three pieces of information (disk size, source peg, destination
 * peg) in a plain shape that Spring can turn into JSON automatically.
 *
 * The fields are public with no getters/setters because Jackson (the
 * JSON library bundled with Spring Boot's web starter) can read and
 * write plain public fields directly - that keeps this class as short
 * as possible, since it holds no logic at all.
 */
public class MoveData {

    public int diskSize;
    public char fromPeg;
    public char toPeg;

    /** Jackson needs a no-argument constructor to build this from incoming JSON. */
    public MoveData() {
    }

    public MoveData(Move move) {
        this.diskSize = move.getDiskSize();
        this.fromPeg = move.getFromPeg();
        this.toPeg = move.getToPeg();
    }
}
