package com.towerofhanoi.web;

import com.towerofhanoi.dsa.GameBoard;
import com.towerofhanoi.dsa.GameEngine;
import com.towerofhanoi.dsa.Move;

import java.util.ArrayList;
import java.util.List;

/**
 * GameStateData is the plain, JSON-friendly snapshot of a game session
 * that travels back and forth between the browser and this server.
 *
 * --- Why this class exists ---
 * This backend is STATELESS: it keeps nothing in memory between one
 * HTTP request and the next (see GameController's class comment for
 * the full reasoning). That means the browser, not the server, is
 * responsible for holding onto the most recent game state and sending
 * it back with every request. GameStateData is exactly that: a copy of
 * everything GameEngine knows, in a shape that converts cleanly to and
 * from JSON.
 *
 * toEngine() rebuilds a real GameEngine (with real DiskStacks inside)
 * from this plain data, and fromEngine() does the reverse. All of the
 * ACTUAL validation - is this a legal Stack state? is this a supported
 * difficulty? - happens inside GameEngine and GameBoard themselves, not
 * here. This class only shuffles data between the JSON world and the
 * DSA world.
 */
public class GameStateData {

    public int numberOfDisks;
    public int[] pegA;
    public int[] pegB;
    public int[] pegC;
    public List<MoveData> moveHistory;
    public int cumulativeValidMoves;

    /** Jackson needs a no-argument constructor to build this from incoming JSON. */
    public GameStateData() {
        this.moveHistory = new ArrayList<MoveData>();
    }

    /**
     * Rebuilds a real GameEngine from this plain data. If the data
     * describes an illegal board (duplicate disk, wrong disk count,
     * disks stacked in the wrong order, and so on), the GameEngine/
     * GameBoard constructor this calls throws IllegalArgumentException -
     * GameController turns that into a clear HTTP error response.
     */
    public GameEngine toEngine() {
        if (pegA == null || pegB == null || pegC == null || moveHistory == null) {
            throw new IllegalArgumentException("The game state sent to the server is missing required fields.");
        }

        List<Move> reconstructedHistory = new ArrayList<Move>();
        for (MoveData moveData : moveHistory) {
            reconstructedHistory.add(new Move(moveData.diskSize, moveData.fromPeg, moveData.toPeg));
        }

        return new GameEngine(numberOfDisks, pegA, pegB, pegC, reconstructedHistory, cumulativeValidMoves);
    }

    /**
     * Takes a snapshot of a live GameEngine, in the JSON-friendly shape
     * this class provides. Used to build the response sent back to the
     * browser after every action.
     */
    public static GameStateData fromEngine(GameEngine engine) {
        GameStateData data = new GameStateData();
        data.numberOfDisks = engine.getNumberOfDisks();
        data.pegA = engine.getBoard().getPegContents(GameBoard.PEG_A);
        data.pegB = engine.getBoard().getPegContents(GameBoard.PEG_B);
        data.pegC = engine.getBoard().getPegContents(GameBoard.PEG_C);
        data.cumulativeValidMoves = engine.getCumulativeValidMoves();

        data.moveHistory = new ArrayList<MoveData>();
        for (Move move : engine.getMoveHistory()) {
            data.moveHistory.add(new MoveData(move));
        }

        return data;
    }
}
