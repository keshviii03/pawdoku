<p align="center"><img src="src/main/resources/static/img/pawdoku-logo.svg" alt="Pawdoku" width="420"></p>

# Pawdoku

Pawdoku is a single-player logic puzzle in the spirit of Sudoku. Instead of digits you place **cats** on a grid of coloured **territories**. The board is validated entirely by a Java Spring Boot server; the browser is a lightweight vanilla-JavaScript client.

Place exactly **N cats on an N×N board**:

1. **One cat per territory** – every coloured territory holds exactly one cat.
2. **One cat per row and column.**
3. **Personal space** – cats may not touch, not even diagonally.
4. **Three hearts** – a wrong placement costs a heart; lose all three and the game is over.

| Difficulty | Grid | Cats | ★★★ | ★★ | ★ |
|---|---|---|---|---|---|
| Kitten | 6×6 | 6 | under 1:30 | 1:30–3:00 | over 3:00 |
| Alley Cat | 8×8 | 8 | under 3:00 | 3:00–5:30 | over 5:30 |
| Lion | 10×10 | 10 | under 5:00 | 5:00–8:30 | over 8:30 |

A 3-star win earns an **Undo Paw 🐾**, a persistent power-up that restores a lost heart and reverts your last mistake.

## Technologies

| Layer | Tech |
|---|---|
| Backend | Java 17+, Spring Boot 3.3, Spring Web (REST), Spring WebSocket, Spring Data JPA, Bean Validation |
| Database | H2 (file-backed, development) · PostgreSQL (production profile) |
| Frontend | Vanilla JavaScript (ES modules), CSS3, one minimal `index.html`. No frameworks, no build step, no TypeScript |
| Tests | JUnit 5, Spring Boot Test, MockMvc |
| Build | Maven |

## Folder structure

```
pawdoku/
├── pom.xml
├── README.md
└── src
    ├── main
    │   ├── java/com/pawdoku
    │   │   ├── PawdokuApplication.java
    │   │   ├── engine/        Pure-Java puzzle engine (no Spring): BoardGenerator, PuzzleSolver,
    │   │   │                  PlacementRules, Difficulty (+star maths), CellCodec
    │   │   ├── domain/        JPA entities: Player, PlayerStatistics, GameSession, GameHistory, UndoPawInventory
    │   │   ├── repository/    Spring Data repositories
    │   │   ├── service/       GameService (all game rules), PlayerService
    │   │   ├── web/           REST controllers, DTOs, error handling, cookie-based PlayerResolver
    │   │   ├── ws/            WebSocket handler, handshake security, broadcast hub
    │   │   └── config/        AppConfig, WebSocketConfig
    │   └── resources
    │       ├── application.properties           (H2, default)
    │       ├── application-postgres.properties  (PostgreSQL profile)
    │       └── static/                          The web frontend, served by Spring Boot
    │           ├── index.html
    │           ├── css/pawdoku.css
    │           ├── img/pawdoku-mark.svg, pawdoku-logo.svg
    │           └── js/  main, api, socket, menu, game, modal, toast, art, dom, format
    └── test
        ├── java/com/pawdoku/engine/BoardGeneratorTest.java
        ├── java/com/pawdoku/service/GameServiceTest.java
        └── java/com/pawdoku/web/GameApiTest.java
```

## Prerequisites

* JDK 17 or newer (the project targets Java 17; no Maven wrapper is included, so install Maven 3.9+ yourself)
* Maven 3.9+
* A modern browser
* (Optional) PostgreSQL 13+ for the production profile

## Run locally

The frontend is plain static files inside the Spring Boot app, so **one command starts everything**:

```bash
mvn spring-boot:run
```

Open <http://localhost:8080>. To use another port: `PORT=9090 mvn spring-boot:run`.

Build and run a jar:

```bash
mvn clean package
java -jar target/pawdoku-1.0.0.jar
```

There is no separate frontend install step. To work on the frontend, edit files under `src/main/resources/static` and refresh the page (caching is disabled in development).

### Database configuration

* **Default (H2):** a file database is created at `./data/pawdoku.mv.db` and survives restarts. Tables are created automatically (`ddl-auto=update`).
* **PostgreSQL:**
  ```bash
  createdb pawdoku
  export PAWDOKU_DB_URL=jdbc:postgresql://localhost:5432/pawdoku
  export PAWDOKU_DB_USER=pawdoku
  export PAWDOKU_DB_PASSWORD=secret
  java -jar target/pawdoku-1.0.0.jar --spring.profiles.active=postgres
  ```

### Players

Players are anonymous. On the first request the server creates a player and sends an HTTP-only `pawdoku_pid` cookie. Stars, Undo Paws, best times and history live in the database against that id, so refreshing or restarting the browser keeps them. Clearing cookies starts a fresh player. If you deploy behind HTTPS, add `.secure(true)` to the cookie builder in `PlayerResolver`.

## Controls

| Action | Desktop | Touch |
|---|---|---|
| Mark / unmark ✕ | Left click | Tap (✕ tool) |
| Place a cat | Right click or double click | Press and hold, or switch to the 🐱 tool and tap |
| Keyboard | Arrows move, `C` place cat, `X` mark, Enter/Space follow the tool | – |

When a cat is placed correctly the client greys out (automatic ×) its row, column, territory and the eight surrounding tiles. These are visually different from your own bold ✕ marks.

## Running the tests

```bash
mvn test
```

* `BoardGeneratorTest` (9 tests): boards for all difficulties have N connected territories, one cat per row/column/territory, no touching cats and **exactly one solution** (also confirmed by an independent brute-force counter), boards differ between games, star thresholds are exact at every boundary, difficulty parsing, codecs.
* `GameServiceTest` (13 tests): placement, wrong tiles and hearts, game over, Undo Paw, one-time reward, persisted statistics/history, elapsed time frozen on completion, pause, game ownership, bounds checks.
* `GameApiTest`: REST behaviour with MockMvc (cookie, JSON shape, no solution leakage, validation errors, 404s).

## Verification status

Be aware of what has and has not been proven so far:

* **Verified:** the puzzle engine and `GameServiceTest` were run under real JUnit 5; the whole frontend was exercised in real Firefox (desktop, tablet and true 390/375/360 px phone viewports, right-click, double-click, WebDriver touch long-press, pause, undo, win, game over, refresh recovery, WebSocket pushes and reconnection, no console errors) against the real `GameService` and `PlayerService` code.
* **Not yet verified by a real Maven build:** the sandbox this was developed in could not download Spring Boot, Hibernate or H2, so `mvn clean test` and `mvn spring-boot:run` have **not** been executed. The Spring wiring (JPA mappings, repository queries, controllers, `@Transactional`/row-locking behaviour, Spring's WebSocket handler, `GameApiTest`) and live PostgreSQL are therefore unverified. If `mvn test` reports a problem, please open an issue or share the output.

## API

All endpoints are JSON. Errors have the shape `{ "code": "…", "message": "…" }`. The hidden solution is **never** included in any response.

### `GET /api/difficulties`
Returns each level: `id, label, size, cats, threeStarSeconds, twoStarSeconds`.

### `POST /api/games/start?difficulty=KITTEN|ALLEY_CAT|LION`
Generates a new board with a unique solution, stores the solution server-side, starts the clock (any unfinished game is abandoned). Returns a **GameState**:

```json
{
  "gameId": "5d0c…", "difficulty": "ALLEY_CAT", "difficultyLabel": "Alley Cat",
  "size": 8, "catsRequired": 8,
  "regions": [[0,0,1,…], …],            // territory id per cell
  "cats": [], "wrongCells": [],
  "hearts": 3, "maxHearts": 3, "mistakes": 0,
  "status": "IN_PROGRESS", "paused": false, "elapsedMs": 0,
  "threeStarSeconds": 180, "twoStarSeconds": 330,
  "undoPaws": 2, "stars": 0, "undoPawAwarded": false, "version": 0
}
```

### `POST /api/games/{gameId}/place-cat`
Body `{ "row": 2, "col": 4 }`. The server checks the move against the hidden solution. Response:

```json
{ "outcome": "CORRECT | WRONG | WON | LOST", "correct": true,
  "reason": "NONE | ADJACENT | ROW | COLUMN | TERRITORY",
  "message": "Purr-fect! Cat placed (3 of 8).",
  "cell": { "row": 2, "col": 4 }, "state": { …GameState… } }
```
A wrong tile deducts a heart and appears in `wrongCells`. `reason` explains which rule (relative to the cats already placed) a wrong tile breaks. On the last correct cat the server returns `WON`, the star rating and the reward flag.
Errors: `400 OUT_OF_BOUNDS | INVALID_INPUT`, `404 GAME_NOT_FOUND`, `409 GAME_OVER | PAUSED | ALREADY_OCCUPIED | ALREADY_TRIED`.

### `POST /api/games/{gameId}/undo`
Spends one Undo Paw, restores one heart, removes the most recent wrong tile. Returns `{ message, revertedCell, state }`.
Errors: `409 NO_UNDO_PAWS | NOTHING_TO_UNDO | GAME_OVER | PAUSED`.

### Other game endpoints
| Method & path | Purpose |
|---|---|
| `GET /api/games/active` | The player's unfinished game (`204` if none). Used to resume after a refresh |
| `GET /api/games/{gameId}` | Current state |
| `POST /api/games/{gameId}/pause` · `/resume` | Pause freezes the clock; moves are rejected while paused |
| `POST /api/games/{gameId}/abandon` | Give up the game |

### `GET /api/player/profile`
`playerId, totalStars, undoPaws, undoPawsEarned, undoPawsUsed, gamesPlayed, gamesWon, gamesLost, gamesAbandoned, threeStarWins, winRate, totalPlayTimeMs, bestTimesMs{KITTEN,ALLEY_CAT,LION}, activeGameId`.

### `GET /api/player/history?limit=20`
Most recent finished games: `gameId, difficulty, result, stars, elapsedMs, catsPlaced, mistakes, undoPawAwarded, finishedAt`.

### WebSocket `ws://host/ws/game?gameId={id}`
Opened by the browser with the player cookie; only the game's owner is accepted. The server pushes `{ "type": "CORRECT|WRONG|WON|LOST|UNDO|PAUSED|RESUMED|ABANDONED|SYNC", "state": GameState }` after every committed change (events are sent *after* the DB transaction commits). The client may send the text `sync` at any time to receive a fresh `SYNC` event; the browser does this every 20 s to keep its timer aligned. Each state carries a monotonically increasing `version` so stale events can be ignored.

## Design notes

* **Server authority.** The solution lives only in the `game_sessions` table and is never mapped into a DTO. The browser cannot place a cat, spend a paw or claim a star rating without the server agreeing. Stars are computed from the server clock (`elapsed = now − start − paused time`).
* **No double rewards.** Every mutating call row-locks the game (`PESSIMISTIC_WRITE`) and the reward is guarded by `rewardGranted`, so refreshes, double clicks, two tabs and retries cannot award a paw twice.
* **Star rule.** Time is compared in whole elapsed seconds, exactly what the player's clock shows: `< 3-star limit` → 3★, `≤ 2-star limit` → 2★, otherwise 1★.
* **Board generation.** (1) randomised backtracking places N cats (one per row/column, none touching); (2) randomised multi-source flood-fill grows N connected territories around them; (3) a backtracking solver counts solutions; while a second solution exists, one tile of it is moved to a neighbouring territory (keeping territories connected and the intended cats in place) until the solution is unique. Measured over 1,050 generated boards: every one valid and unique; 6×6 and 8×8 take a few ms, 10×10 averages ~0.14 s (95th percentile ~0.55 s, worst seen ~1.1 s).
* **Manual ✕ marks** are a browser-side convenience (kept in `localStorage` per game); everything that affects scoring is on the server.
