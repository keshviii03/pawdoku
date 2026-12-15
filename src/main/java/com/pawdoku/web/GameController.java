package com.pawdoku.web;

import com.pawdoku.engine.Difficulty;
import com.pawdoku.service.GameService;
import com.pawdoku.web.Dtos.DifficultyDto;
import com.pawdoku.web.Dtos.GameStateDto;
import com.pawdoku.web.Dtos.PlaceCatRequest;
import com.pawdoku.web.Dtos.PlaceCatResponse;
import com.pawdoku.web.Dtos.UndoResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.Arrays;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class GameController {
    private final GameService games;
    private final PlayerResolver resolver;

    public GameController(GameService games, PlayerResolver resolver) {
        this.games = games;
        this.resolver = resolver;
    }

    @GetMapping("/difficulties")
    public List<DifficultyDto> difficulties() {
        return Arrays.stream(Difficulty.values())
                .map(d -> new DifficultyDto(d.name(), d.label(), d.size(), d.size(), d.threeStarSeconds(),
                        d.twoStarSeconds()))
                .toList();
    }

    @PostMapping("/games/start")
    public GameStateDto start(@RequestParam String difficulty, HttpServletRequest req, HttpServletResponse res) {
        return games.start(resolver.resolve(req, res), Difficulty.parse(difficulty));
    }

    /** The player's unfinished game, if any (used to resume after a refresh). */
    @GetMapping("/games/active")
    public ResponseEntity<GameStateDto> active(HttpServletRequest req, HttpServletResponse res) {
        return games.active(resolver.resolve(req, res))
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @GetMapping("/games/{gameId}")
    public GameStateDto get(@PathVariable String gameId, HttpServletRequest req, HttpServletResponse res) {
        return games.state(gameId, resolver.resolve(req, res));
    }

    @PostMapping("/games/{gameId}/place-cat")
    public PlaceCatResponse placeCat(@PathVariable String gameId, @Valid @RequestBody PlaceCatRequest body,
                                     HttpServletRequest req, HttpServletResponse res) {
        return games.placeCat(gameId, resolver.resolve(req, res), body.row(), body.col());
    }

    @PostMapping("/games/{gameId}/undo")
    public UndoResponse undo(@PathVariable String gameId, HttpServletRequest req, HttpServletResponse res) {
        return games.undo(gameId, resolver.resolve(req, res));
    }

    @PostMapping("/games/{gameId}/pause")
    public GameStateDto pause(@PathVariable String gameId, HttpServletRequest req, HttpServletResponse res) {
        return games.pause(gameId, resolver.resolve(req, res));
    }

    @PostMapping("/games/{gameId}/resume")
    public GameStateDto resume(@PathVariable String gameId, HttpServletRequest req, HttpServletResponse res) {
        return games.resume(gameId, resolver.resolve(req, res));
    }

    @PostMapping("/games/{gameId}/abandon")
    public GameStateDto abandon(@PathVariable String gameId, HttpServletRequest req, HttpServletResponse res) {
        return games.abandon(gameId, resolver.resolve(req, res));
    }
}
