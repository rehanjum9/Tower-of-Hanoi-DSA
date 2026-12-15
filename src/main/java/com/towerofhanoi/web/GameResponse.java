package com.towerofhanoi.web;

/**
 * GameResponse is the one JSON shape returned by every endpoint that
 * acts on a game session (/new, /move, /hint, /undo, /restart,
 * /difficulty). Using the same shape everywhere keeps the frontend
 * (built in a later phase) simple: it always knows where to find the
 * updated state, no matter which action it just asked for.
 *
 * Fields that do not apply to a particular action are simply left at
 * their default value - for example, "hint" is only ever filled in by
 * the /hint endpoint, and is null everywhere else.
 */
public class GameResponse {

    /** The full game state after this action - always present, so the browser can just save it. */
    public GameStateData state;

    /** The mathematical minimum moves for the current difficulty (2^numberOfDisks - 1). */
    public int minimumMoves;

    /** True once every disk is on Peg C. */
    public boolean puzzleSolved;

    /**
     * True only on the exact request where the puzzle FIRST became
     * solved - comparing "solved before this action" against "solved
     * after this action". This is how repeated or duplicate requests
     * are stopped from reporting the same victory more than once; see
     * GameController for the full explanation.
     */
    public boolean justCompleted;

    /** Whether the requested action (move/undo/etc.) actually happened. */
    public boolean actionSucceeded;

    /** A clear, beginner-friendly description of what happened or why it was rejected. */
    public String message;

    /** Only populated by the /hint endpoint; null for every other action. */
    public MoveData hint;
}
