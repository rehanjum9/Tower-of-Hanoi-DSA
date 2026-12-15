package com.towerofhanoi.web;

import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * GameControllerIntegrationTest checks the REST API itself: real JSON
 * requests, dispatched through Spring's actual MVC machinery, against
 * every endpoint in GameController. This is deliberately kept separate
 * from the dependency-free DSA tests in com.towerofhanoi.dsa (run via
 * AllTests, with no Spring Boot or JUnit involved at all) - the DSA
 * core's correctness was already proven there; these tests exist only
 * to prove the WEB LAYER wires that core up to HTTP/JSON correctly.
 *
 * --- Why MockMvc instead of starting a real server ---
 * MockMvc sends a fake HTTP request straight into Spring's own request
 * handling (the same code a real browser request would hit), without
 * ever opening a real network port. That makes it faster and simpler to
 * reason about than spinning up a real embedded Tomcat server - no port
 * numbers, no actual sockets, just "pretend an HTTP request like this
 * arrived, and check what came back."
 *
 * ObjectMapper is Jackson's JSON (de)serializer - the exact same one
 * Spring itself uses to convert our DTOs to/from JSON automatically. We
 * use it directly here only to build request bodies and read responses
 * back into our DTO classes for easy, readable assertions.
 */
@SpringBootTest
@AutoConfigureMockMvc
class GameControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void newGameStartsWithAllDisksOnPegA() throws Exception {
        GameResponse response = postNewGame(3);

        assertTrue(response.actionSucceeded);
        assertEquals(3, response.state.numberOfDisks);
        assertArrayEquals(new int[]{3, 2, 1}, response.state.pegA);
        assertEquals(0, response.state.pegB.length);
        assertEquals(7, response.minimumMoves);
        assertFalse(response.puzzleSolved);
    }

    @Test
    void legalMoveUpdatesStateAndIncrementsBothCounters() throws Exception {
        GameStateData startState = freshStateFor(3);

        GameResponse response = postMove(startState, 'A', 'C');

        assertTrue(response.actionSucceeded);
        assertEquals(1, response.state.cumulativeValidMoves);
        assertEquals(1, response.state.moveHistory.size());
        assertArrayEquals(new int[]{1}, response.state.pegC);
        assertArrayEquals(new int[]{3, 2}, response.state.pegA);
    }

    @Test
    void illegalMoveFromEmptyPegDoesNotChangeStateOrCounters() throws Exception {
        GameStateData startState = freshStateFor(3);

        GameResponse response = postMove(startState, 'B', 'C'); // Peg B starts empty

        assertFalse(response.actionSucceeded);
        assertEquals(0, response.state.cumulativeValidMoves);
        assertTrue(response.state.moveHistory.isEmpty());
        assertEquals("Peg B has no disks to move.", response.message);
    }

    @Test
    void illegalMoveOntoSmallerDiskIsRejectedWithAClearMessage() throws Exception {
        GameStateData startState = freshStateFor(3);
        GameResponse afterFirstMove = postMove(startState, 'A', 'C'); // disk 1 -> C

        GameResponse response = postMove(afterFirstMove.state, 'A', 'C'); // disk 2 onto disk 1

        assertFalse(response.actionSucceeded);
        assertEquals("A bigger disk cannot be placed on top of a smaller disk.", response.message);
    }

    @Test
    void hintSuggestsTheFirstTextbookMoveFromTheStartingPosition() throws Exception {
        GameStateData startState = freshStateFor(3);

        GameResponse response = postState("/api/hanoi/hint", startState);

        assertNotNull(response.hint);
        assertEquals(1, response.hint.diskSize);
        assertEquals('A', response.hint.fromPeg);
        assertEquals('C', response.hint.toPeg);
    }

    @Test
    void hintAfterVictoryReturnsNullInsteadOfAnError() throws Exception {
        GameStateData solved = new GameStateData();
        solved.numberOfDisks = 3;
        solved.pegA = new int[0];
        solved.pegB = new int[0];
        solved.pegC = new int[]{3, 2, 1};
        solved.moveHistory = new ArrayList<MoveData>();
        solved.cumulativeValidMoves = 7;

        GameResponse response = postState("/api/hanoi/hint", solved);

        assertTrue(response.puzzleSolved);
        assertNull(response.hint);
        assertEquals("The puzzle is already solved - no hint needed.", response.message);
    }

    @Test
    void undoReversesTheLastMoveButNeverDecreasesCumulativeMoves() throws Exception {
        GameStateData startState = freshStateFor(3);
        GameResponse afterMove = postMove(startState, 'A', 'C');

        GameResponse afterUndo = postState("/api/hanoi/undo", afterMove.state);

        assertTrue(afterUndo.actionSucceeded);
        assertTrue(afterUndo.state.moveHistory.isEmpty());
        assertArrayEquals(new int[]{3, 2, 1}, afterUndo.state.pegA);
        assertEquals(1, afterUndo.state.cumulativeValidMoves); // never goes down
    }

    @Test
    void undoWithEmptyHistoryIsHandledSafely() throws Exception {
        GameStateData startState = freshStateFor(3);

        GameResponse response = postState("/api/hanoi/undo", startState);

        assertFalse(response.actionSucceeded);
        assertEquals("There is no move to undo yet.", response.message);
    }

    @Test
    void restartResetsTheBoardButKeepsCumulativeMoves() throws Exception {
        GameStateData startState = freshStateFor(3);
        GameResponse afterMove = postMove(startState, 'A', 'C');

        GameResponse afterRestart = postState("/api/hanoi/restart", afterMove.state);

        assertArrayEquals(new int[]{3, 2, 1}, afterRestart.state.pegA);
        assertTrue(afterRestart.state.moveHistory.isEmpty());
        assertEquals(1, afterRestart.state.cumulativeValidMoves);
        assertEquals(3, afterRestart.state.numberOfDisks);
    }

    @Test
    void difficultySwitchRebuildsTheBoardAndRecalculatesMinimumMoves() throws Exception {
        GameStateData startState = freshStateFor(3);

        MvcResult result = mockMvc.perform(post("/api/hanoi/difficulty")
                        .param("newNumberOfDisks", "5")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(startState)))
                .andExpect(status().isOk())
                .andReturn();
        GameResponse response = readResponse(result, GameResponse.class);

        assertEquals(5, response.state.numberOfDisks);
        assertEquals(31, response.minimumMoves);
        assertArrayEquals(new int[]{5, 4, 3, 2, 1}, response.state.pegA);
    }

    @Test
    void solutionEndpointReturnsTheClassicSevenStepSequenceForThreeDisks() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/hanoi/solution").param("numberOfDisks", "3"))
                .andExpect(status().isOk())
                .andReturn();
        SolutionResponse response = readResponse(result, SolutionResponse.class);

        assertEquals(7, response.minimumMoves);
        assertEquals(7, response.moves.size());
        assertEquals(1, response.moves.get(0).diskSize);
        assertEquals('A', response.moves.get(0).fromPeg);
        assertEquals('C', response.moves.get(0).toPeg);
    }

    @Test
    void unsupportedDifficultyReturnsBadRequestWithAClearMessage() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/hanoi/new").param("numberOfDisks", "2"))
                .andExpect(status().isBadRequest())
                .andReturn();
        ErrorResponse response = readResponse(result, ErrorResponse.class);

        assertTrue(response.message.contains("3, 4, or 5"));
    }

    @Test
    void malformedBoardStateWithADuplicateDiskReturnsBadRequest() throws Exception {
        GameStateData malformed = freshStateFor(3);
        malformed.pegB = new int[]{2}; // disk 2 now exists on both Peg A and Peg B

        mockMvc.perform(post("/api/hanoi/undo")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(malformed)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void negativeCumulativeMoveCountReturnsBadRequest() throws Exception {
        GameStateData malformed = freshStateFor(3);
        malformed.cumulativeValidMoves = -1;

        mockMvc.perform(post("/api/hanoi/undo")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(malformed)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void invalidPegLetterReturnsBadRequest() throws Exception {
        GameStateData startState = freshStateFor(3);

        mockMvc.perform(post("/api/hanoi/move")
                        .param("fromPeg", "X")
                        .param("toPeg", "C")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(startState)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void winningMoveReportsJustCompletedExactlyOnceNotOnARepeatedRequest() throws Exception {
        GameStateData almostDone = new GameStateData();
        almostDone.numberOfDisks = 3;
        almostDone.pegA = new int[]{1};
        almostDone.pegB = new int[0];
        almostDone.pegC = new int[]{3, 2};
        almostDone.moveHistory = sixMoveHistoryTowardVictory();
        almostDone.cumulativeValidMoves = 6;

        GameResponse winningResponse = postMove(almostDone, 'A', 'C');
        assertTrue(winningResponse.puzzleSolved);
        assertTrue(winningResponse.justCompleted);

        // Simulate a repeated/duplicate request by sending the now-solved
        // state again - this must NOT report justCompleted a second time.
        GameResponse repeatedRequest = postState("/api/hanoi/hint", winningResponse.state);
        assertTrue(repeatedRequest.puzzleSolved);
        assertFalse(repeatedRequest.justCompleted);
    }

    @Test
    void twoIndependentRequestsNeverShareStateBecauseTheServerIsStateless() throws Exception {
        GameStateData player1State = freshStateFor(3);
        GameStateData player2State = freshStateFor(5);

        GameResponse player1Response = postMove(player1State, 'A', 'C');
        GameResponse player2Response = postMove(player2State, 'A', 'B');

        assertEquals(3, player1Response.state.numberOfDisks);
        assertEquals(5, player2Response.state.numberOfDisks);
        assertEquals(1, player1Response.state.cumulativeValidMoves);
        assertEquals(1, player2Response.state.cumulativeValidMoves);
    }

    // ---------------------------------------------------------------
    // Small helper methods used only by these tests.
    // ---------------------------------------------------------------

    private GameResponse postNewGame(int numberOfDisks) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/hanoi/new").param("numberOfDisks", String.valueOf(numberOfDisks)))
                .andExpect(status().isOk())
                .andReturn();
        return readResponse(result, GameResponse.class);
    }

    private GameResponse postMove(GameStateData state, char fromPeg, char toPeg) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/hanoi/move")
                        .param("fromPeg", String.valueOf(fromPeg))
                        .param("toPeg", String.valueOf(toPeg))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(state)))
                .andExpect(status().isOk())
                .andReturn();
        return readResponse(result, GameResponse.class);
    }

    private GameResponse postState(String url, GameStateData state) throws Exception {
        MvcResult result = mockMvc.perform(post(url)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(state)))
                .andExpect(status().isOk())
                .andReturn();
        return readResponse(result, GameResponse.class);
    }

    private <T> T readResponse(MvcResult result, Class<T> responseType) throws Exception {
        String json = result.getResponse().getContentAsString();
        return objectMapper.readValue(json, responseType);
    }

    private GameStateData freshStateFor(int numberOfDisks) {
        GameStateData state = new GameStateData();
        state.numberOfDisks = numberOfDisks;
        state.pegA = fullTowerArray(numberOfDisks);
        state.pegB = new int[0];
        state.pegC = new int[0];
        state.moveHistory = new ArrayList<MoveData>();
        state.cumulativeValidMoves = 0;
        return state;
    }

    private int[] fullTowerArray(int numberOfDisks) {
        int[] tower = new int[numberOfDisks];
        for (int i = 0; i < numberOfDisks; i++) {
            tower[i] = numberOfDisks - i;
        }
        return tower;
    }

    private List<MoveData> sixMoveHistoryTowardVictory() {
        List<MoveData> history = new ArrayList<MoveData>();
        history.add(moveData(1, 'A', 'C'));
        history.add(moveData(2, 'A', 'B'));
        history.add(moveData(1, 'C', 'B'));
        history.add(moveData(3, 'A', 'C'));
        history.add(moveData(1, 'B', 'A'));
        history.add(moveData(2, 'B', 'C'));
        return history;
    }

    private MoveData moveData(int diskSize, char fromPeg, char toPeg) {
        MoveData data = new MoveData();
        data.diskSize = diskSize;
        data.fromPeg = fromPeg;
        data.toPeg = toPeg;
        return data;
    }
}
