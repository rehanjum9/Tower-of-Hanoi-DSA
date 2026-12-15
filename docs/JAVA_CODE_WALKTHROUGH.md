# Java Code Walkthrough

This document explains the five core Java classes that make up the DSA
engine of this project. It is written to support the technical report and
video presentation — the explanations here are the same ones you can give
confidently in your own words, because they describe exactly what the code
does, with nothing invented or simplified to the point of being wrong.

All five classes live in `src/main/java/com/towerofhanoi/dsa/` and were
reviewed in Phase 6 specifically for simplicity: beginner-friendly syntax,
descriptive names, straightforward control flow, and no unnecessary
abstraction. **No changes were needed to any of the five classes** — they
already met the bar. This document also distinguishes where the code
genuinely *is* O(1) from where it is not, since conflating the two is an
easy mistake to make when explaining Java code under pressure.

---

## 1. `DiskStack.java` — the Stack ADT

This is the one class that is "just" a stack — it has no idea Tower of
Hanoi rules even exist.

```java
public class DiskStack {
    private int[] disks;      // fixed-size array holding the disk sizes
    private int topIndex;     // index of the top element; -1 means empty

    public DiskStack(int capacity) {
        disks = new int[capacity];
        topIndex = -1;
    }

    public boolean isEmpty() { return topIndex == -1; }
    public boolean isFull()  { return topIndex == disks.length - 1; }
    public int size()        { return topIndex + 1; }

    public void push(int diskSize) {
        if (isFull()) {
            throw new IllegalStateException("Cannot push: this peg is already full.");
        }
        topIndex = topIndex + 1;
        disks[topIndex] = diskSize;
    }

    public int pop() {
        if (isEmpty()) {
            throw new IllegalStateException("Cannot pop: this peg has no disks.");
        }
        int removedDisk = disks[topIndex];
        topIndex = topIndex - 1;
        return removedDisk;
    }

    public int peek() {
        if (isEmpty()) {
            throw new IllegalStateException("Cannot peek: this peg has no disks.");
        }
        return disks[topIndex];
    }
}
```

**How to explain it:** a Stack is a Last-In, First-Out (LIFO) structure —
the last thing you put in is the first thing you take out, like a stack of
plates. Here, the stack is backed by a plain array (`disks`) plus one
integer (`topIndex`) that remembers where the "top" currently is. Nothing
fancy: `push` just writes one array slot further along and moves the
pointer; `pop` reads the slot at the pointer and moves it back; `peek`
reads without moving the pointer at all.

**Why a fixed-capacity array, not an `ArrayList`?** A peg can never hold
more disks than the puzzle has in total, so the maximum size is known the
moment the stack is created — there is no need for a structure that can
grow. This is also exactly what the assignment calls for: "a custom
array-based Stack ADT."

**Complexity:** `push`, `pop`, `peek`, `isEmpty`, `isFull`, `size` are all
**O(1)** — each one does a fixed, small number of array/field operations
with no loop. `toArray()` (used to snapshot a peg for display) is
**O(k)**, where k is how many disks are currently on that peg (at most the
total disk count, so at most 5 in this project).

---

## 2. `Move.java` — a data holder

```java
public class Move {
    private final int diskSize;
    private final char fromPeg;
    private final char toPeg;

    public Move(int diskSize, char fromPeg, char toPeg) {
        this.diskSize = diskSize;
        this.fromPeg = fromPeg;
        this.toPeg = toPeg;
    }
    // getDiskSize(), getFromPeg(), getToPeg(), toString()
}
```

**How to explain it:** this is the simplest class in the project on
purpose — it is a labelled container for three facts (which disk, from
which peg, to which peg), nothing more. It has no logic of its own. It is
used in two places: as one entry in the recursive solver's output list,
and as one entry in the on-screen move history.

---

## 3. `GameBoard.java` — Tower of Hanoi rules on top of three Stacks

```java
public class GameBoard {
    private final DiskStack pegA;
    private final DiskStack pegB;
    private final DiskStack pegC;
    private final int numberOfDisks;
    private int validMoveCount;

    public boolean isMoveLegal(char fromPeg, char toPeg) {
        if (fromPeg == toPeg) {
            return false;
        }
        DiskStack source = getPeg(fromPeg);
        DiskStack target = getPeg(toPeg);
        if (source.isEmpty()) {
            return false;
        }
        if (target.isEmpty()) {
            return true;
        }
        return source.peek() < target.peek();
    }

    public boolean moveDisk(char fromPeg, char toPeg) {
        if (!isMoveLegal(fromPeg, toPeg)) {
            return false;
        }
        int movingDisk = getPeg(fromPeg).pop();
        getPeg(toPeg).push(movingDisk);
        validMoveCount++;
        return true;
    }
}
```

**How to explain it:** `GameBoard` owns exactly three `DiskStack`
objects, one per peg, and knows the two rules that `DiskStack` itself
doesn't: (1) a move is only legal if the disk being moved is smaller than
whatever is already on the destination peg (or the destination is empty),
and (2) the move counter only increases when a move actually, physically
happens. `isMoveLegal()` is deliberately read-only (it calls `peek()`,
never `pop()`), so the frontend can ask "would this be allowed?" and show
a clear error message *before* anything changes — `moveDisk()` always
checks legality first and does nothing at all if the answer is no.

**Validated reconstruction:** `GameBoard` has a second constructor that
accepts three raw arrays (bottom-to-top disk contents for each peg) and
rebuilds the stacks from them — but only after checking that every peg is
in strictly decreasing order and that every disk from 1 to `numberOfDisks`
appears exactly once across all three pegs combined. This is what lets the
stateless backend safely trust (or safely reject) a board state sent back
by the browser.

**Complexity:** `isMoveLegal()` and `moveDisk()` are **O(1)** (a constant
number of stack operations, each themselves O(1)). The validating
constructor is **O(n)** (it inspects every disk once). `getDiskLocations()`
is also **O(n)**.

---

## 4. `HanoiSolver.java` — recursion, twice

This class has two independent recursive algorithms. Both are static
methods — there is no need for an instance, since neither one depends on
any stored state.

### 4a. The classic solver

```java
private static void generateMoves(int diskCount, char fromPeg, char toPeg, char sparePeg, List<Move> moveList) {
    if (diskCount == 0) {
        return; // base case
    }
    generateMoves(diskCount - 1, fromPeg, sparePeg, toPeg, moveList);   // move n-1 disks to the spare peg
    moveList.add(new Move(diskCount, fromPeg, toPeg));                  // move the largest disk to the target
    generateMoves(diskCount - 1, sparePeg, toPeg, fromPeg, moveList);   // move n-1 disks onto the largest disk
}
```

**The recurrence:** to move `n` disks, you (1) move the top `n-1` disks
out of the way onto the spare peg, (2) move the one remaining (largest)
disk to the target, then (3) move those `n-1` disks from the spare peg
onto the target, on top of the disk that's now there. Steps 1 and 3 are
each "the same problem, but with one fewer disk" — that's the recursion.
Written as a formula: **T(n) = 2·T(n-1) + 1**, with the base case
**T(0) = 0** (no disks, no moves). Solving that recurrence gives the
closed form **2ⁿ - 1**.

**The exact recursive call tree for n = 3** (traced by hand against the
real parameter order above, and separately confirmed by actually running
the code and comparing the output): see `REPORT_EVIDENCE.md` for the full
tree. The short version: the calls in order produce exactly the brief's
required sequence — Disk 1 (A→C), Disk 2 (A→B), Disk 1 (C→B), Disk 3
(A→C), Disk 1 (B→A), Disk 2 (B→C), Disk 1 (A→C).

**Time complexity: O(2ⁿ).** Every call to `generateMoves(diskCount, ...)`
makes two further calls to `generateMoves(diskCount - 1, ...)`. That
doubling at every level is precisely what `T(n) = 2T(n-1) + 1` describes.

**Space complexity — two different numbers, don't mix them up:**
- The **call stack** (how deep the chain of "waiting" method calls gets)
  is **O(n)**. Even though there are exponentially many calls *in total*,
  only one chain is ever "open" at once — the recursion goes all the way
  down to the base case before anything returns, so at most `n` stack
  frames exist simultaneously.
- The **returned `moveList`**, on the other hand, ends up holding
  `2ⁿ - 1` entries — one per move — because every one of those
  exponentially-many calls that reaches the "add a move" line contributes
  one entry. So storing the *complete solution* needs **O(2ⁿ)** space,
  even though computing it only ever used O(n) call-stack space along the
  way. This distinction is worth stating explicitly in the report, since
  it is easy to accidentally claim recursion is "O(n) space" without
  noticing that the *output* is a different, much bigger thing.

### 4b. The state-aware hint algorithm

```java
private static Move findNextMoveTowardTarget(int diskNumber, char[] diskLocations, char targetPeg) {
    if (diskNumber == 0) {
        return null;
    }
    char currentPeg = diskLocations[diskNumber];
    if (currentPeg == targetPeg) {
        return findNextMoveTowardTarget(diskNumber - 1, diskLocations, targetPeg);
    }
    char outOfTheWayPeg = findThirdPeg(currentPeg, targetPeg);
    Move pendingSmallerMove = findNextMoveTowardTarget(diskNumber - 1, diskLocations, outOfTheWayPeg);
    if (pendingSmallerMove != null) {
        return pendingSmallerMove;
    }
    return new Move(diskNumber, currentPeg, targetPeg);
}
```

**Why this exists separately from `solve()`:** `solve()` above always
assumes every disk starts on one single peg. A real player might reach a
legal arrangement the textbook solution never visits — picking the
"other" empty peg first, using Undo, switching difficulty mid-way. The
Hint button has to give a genuinely optimal answer from *any* legal
arrangement, not just the ones along the one textbook path.

**How it reasons:** think about disks from biggest to smallest. For the
disk currently being considered: if it is already on the target peg, its
job is done — ask the same question about the next smaller disk, aiming
at the same target. If it is *not* home yet, every smaller disk has to be
completely out of the way first — on whichever peg is neither this disk's
current peg nor the target (with only 3 pegs total, naming two fixes the
third). So the method first asks the smaller-disk version of the same
question, aimed at that "out of the way" peg; if there's still a pending
move there, that's the answer. Only once the smaller disks report
"nothing left to do" does this disk's own move become the answer.

**The key design choice:** the "out of the way" peg is worked out **fresh,
every single recursive call**, from where disks actually are right now —
not assumed in advance based on a fixed role. That is exactly what makes
this keep giving the correct, optimal answer no matter how the player
actually got to the current position. This was not just asserted — it was
checked **exhaustively** against an independent Breadth-First Search
reference across all 351 legal board configurations (27+81+243, for 3, 4,
and 5 disks), with zero mismatches (see `HintAlgorithmTest`, kept entirely
in test code — the production hint algorithm stays recursive, as the
assignment's recursion focus calls for).

**Complexity: O(n) time, O(n) space.** Exactly one recursive call per
disk, at most — `diskNumber` only ever decreases by one, with no
branching into two self-calls the way `generateMoves` has.

---

## 5. `GameEngine.java` — one play session

```java
public boolean makeMove(char fromPeg, char toPeg) {
    boolean moveSucceeded = board.moveDisk(fromPeg, toPeg);
    if (!moveSucceeded) {
        return false;
    }
    int[] destinationPegContents = board.getPegContents(toPeg);
    int movedDiskSize = destinationPegContents[destinationPegContents.length - 1];
    moveHistory.add(new Move(movedDiskSize, fromPeg, toPeg));
    cumulativeValidMoves++;
    return true;
}

public boolean undoLastMove() {
    if (moveHistory.isEmpty()) {
        return false;
    }
    Move lastMove = moveHistory.remove(moveHistory.size() - 1);
    board.undoLastMove(lastMove.getFromPeg(), lastMove.getToPeg());
    victoryAlreadyRecorded = false;
    return true;
}
```

**How to explain it:** `GameBoard` only knows about one puzzle's rules.
`GameEngine` wraps it with everything a real *session* needs on top: a
move history (an `ArrayList<Move>`, used here the way a Stack would be
used — new moves are added to the end, and Undo removes from the end,
most-recent-first), Restart, difficulty switching, and the counting rules
described in its own class comment (a *current puzzle* move count that
can go down on Undo, versus a *cumulative challenge* move count that
never does).

**Why `ArrayList`, not a second custom Stack class?** Disk count is
always small and fixed (3, 4, or 5), so a fixed-capacity array made sense
for `DiskStack`. Move history has no such ceiling — a player could
shuffle disks back and forth indefinitely within one puzzle — so a
growable list is the honestly correct tool here, not a stylistic choice.

**Complexity — not everything here is O(1):**
- `makeMove()` and `undoLastMove()` **are** O(1) amortized:
  `ArrayList.add()` and `ArrayList.remove(size() - 1)` (removing from the
  very end) are both O(1) amortized — removing from the *front* or middle
  of an `ArrayList` would be O(k), but this code never does that.
- `getMoveHistory()` is **O(k)**, where k is how many moves have been made
  on the current puzzle — it deliberately returns a *copy* of the list
  (`new ArrayList<Move>(moveHistory)`), so that nothing outside this class
  can corrupt the real history by accident. That copy takes time
  proportional to its size.
- `getHint()` is **O(n)** in disk count, because it calls the recursive
  `findOptimalHint()` described above.
- `restartPuzzle()` and `switchDifficulty()` are **O(n)** in disk count,
  because they construct a brand new `GameBoard`, which pushes
  `numberOfDisks` disks onto Peg A one at a time. With n never exceeding 5
  in this project, this is effectively instant in practice — but it is
  not O(1) in principle, and the report should not claim otherwise.

---

## Summary table

| Method | Class | Complexity |
|---|---|---|
| `push`, `pop`, `peek`, `isEmpty`, `size` | `DiskStack` | O(1) |
| `toArray()` | `DiskStack` | O(k) — k = disks on that peg |
| `isMoveLegal()`, `moveDisk()` | `GameBoard` | O(1) |
| Validating constructor | `GameBoard` | O(n) — n = total disks |
| `getDiskLocations()` | `GameBoard` | O(n) |
| `solve()` (time) | `HanoiSolver` | O(2ⁿ) |
| `solve()`'s call-stack (space) | `HanoiSolver` | O(n) |
| `solve()`'s returned list (storage) | `HanoiSolver` | O(2ⁿ) — a different number from the line above |
| `findOptimalHint()` | `HanoiSolver` | O(n) time, O(n) space |
| `makeMove()`, `undoLastMove()` | `GameEngine` | O(1) amortized |
| `getMoveHistory()` | `GameEngine` | O(k) — k = moves on current puzzle |
| `getHint()` | `GameEngine` | O(n) |
| `restartPuzzle()`, `switchDifficulty()` | `GameEngine` | O(n) |
