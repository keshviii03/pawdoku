package com.pawdoku.web;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class GameApiTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;

    private Cookie startAndGetCookie(String difficulty) throws Exception {
        MvcResult res = mvc.perform(post("/api/games/start").param("difficulty", difficulty))
                .andExpect(status().isOk()).andReturn();
        String setCookie = res.getResponse().getHeader("Set-Cookie");
        assertNotNull(setCookie, "first visit must set the player cookie");
        String[] kv = setCookie.split(";")[0].split("=", 2);
        return new Cookie(kv[0], kv[1]);
    }

    @Test
    void startReturnsBoardAndNeverTheSolution() throws Exception {
        MvcResult res = mvc.perform(post("/api/games/start").param("difficulty", "ALLEY_CAT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(8))
                .andExpect(jsonPath("$.regions.length()").value(8))
                .andExpect(jsonPath("$.hearts").value(3))
                .andExpect(jsonPath("$.undoPaws").value(0))
                .andReturn();
        assertFalse(res.getResponse().getContentAsString().toLowerCase().contains("solution"));
    }

    @Test
    void rejectsUnknownDifficulty() throws Exception {
        mvc.perform(post("/api/games/start").param("difficulty", "dragon"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void validatesPlacementBodies() throws Exception {
        Cookie cookie = startAndGetCookie("KITTEN");
        String id = mapper.readTree(mvc.perform(get("/api/games/active").cookie(cookie)).andReturn()
                .getResponse().getContentAsString()).get("gameId").asText();

        mvc.perform(post("/api/games/" + id + "/place-cat").cookie(cookie)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        mvc.perform(post("/api/games/" + id + "/place-cat").cookie(cookie)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"row\":99,\"col\":0}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("OUT_OF_BOUNDS"));
        mvc.perform(post("/api/games/" + id + "/undo").cookie(cookie))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NOTHING_TO_UNDO"));
    }

    @Test
    void anotherVisitorCannotTouchTheGame() throws Exception {
        Cookie owner = startAndGetCookie("KITTEN");
        JsonNode game = mapper.readTree(mvc.perform(get("/api/games/active").cookie(owner)).andReturn()
                .getResponse().getContentAsString());
        mvc.perform(get("/api/games/" + game.get("gameId").asText()))   // no cookie -> a brand-new player
                .andExpect(status().isNotFound());
    }

    @Test
    void profileAndDifficultiesAreAvailable() throws Exception {
        Cookie cookie = startAndGetCookie("LION");
        mvc.perform(get("/api/player/profile").cookie(cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalStars").value(0))
                .andExpect(jsonPath("$.undoPaws").value(0))
                .andExpect(jsonPath("$.activeGameId").isNotEmpty());
        mvc.perform(get("/api/difficulties"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("KITTEN"))
                .andExpect(jsonPath("$[0].threeStarSeconds").value(90))
                .andExpect(jsonPath("$[2].twoStarSeconds").value(510));
    }

    @Test
    void unknownApiPathsReturn404NotServerError() throws Exception {
        mvc.perform(get("/api/does-not-exist")).andExpect(status().isNotFound());
    }
}
