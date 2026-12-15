package com.pawdoku.web;

import com.pawdoku.service.PlayerService;
import com.pawdoku.web.Dtos.GameHistoryDto;
import com.pawdoku.web.Dtos.PlayerProfileDto;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/player")
public class PlayerController {
    private final PlayerService players;
    private final PlayerResolver resolver;

    public PlayerController(PlayerService players, PlayerResolver resolver) {
        this.players = players;
        this.resolver = resolver;
    }

    @GetMapping("/profile")
    public PlayerProfileDto profile(HttpServletRequest req, HttpServletResponse res) {
        return players.profile(resolver.resolve(req, res));
    }

    @GetMapping("/history")
    public List<GameHistoryDto> history(@RequestParam(defaultValue = "20") int limit, HttpServletRequest req,
                                        HttpServletResponse res) {
        return players.history(resolver.resolve(req, res), Math.max(1, Math.min(limit, 100)));
    }
}
