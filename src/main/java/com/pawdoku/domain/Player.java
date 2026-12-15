package com.pawdoku.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** An anonymous player, identified by a random id stored in an HTTP-only cookie. */
@Entity
@Table(name = "players")
public class Player {
    @Id
    @Column(length = 36)
    private String id;

    @Column(nullable = false)
    private Instant createdAt;

    protected Player() { }

    public Player(String id, Instant createdAt) {
        this.id = id;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public Instant getCreatedAt() { return createdAt; }
}
