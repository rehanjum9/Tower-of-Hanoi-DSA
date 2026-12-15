package com.towerofhanoi.web;

import java.util.List;

/**
 * SolutionResponse is returned by the /solution endpoint, used for the
 * educational Step-by-Step Learning Mode. Unlike GameResponse, it does
 * not depend on any player's current game state at all - the full
 * optimal solution for a given number of disks is always the same
 * sequence of moves, so this is a pure "look-up", not an action.
 */
public class SolutionResponse {

    public int numberOfDisks;
    public int minimumMoves;
    public List<MoveData> moves;
}
