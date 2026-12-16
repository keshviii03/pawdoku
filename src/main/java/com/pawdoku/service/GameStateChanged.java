package com.pawdoku.service;

import com.pawdoku.web.Dtos.GameEvent;

/** Spring application event published inside a transaction and broadcast over WebSocket after it commits. */
public record GameStateChanged(String gameId, GameEvent event) { }
