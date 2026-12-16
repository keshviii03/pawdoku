package com.pawdoku.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** The player's persistent stock of Undo Paw power-ups. */
@Entity
@Table(name = "undo_paw_inventory")
public class UndoPawInventory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 36)
    private String playerId;

    private int balance;
    private int totalEarned;
    private int totalUsed;

    protected UndoPawInventory() { }

    public UndoPawInventory(String playerId) { this.playerId = playerId; }

    public int getBalance() { return balance; }
    public int getTotalEarned() { return totalEarned; }
    public int getTotalUsed() { return totalUsed; }

    public void award() {
        balance++;
        totalEarned++;
    }

    /** @return false (and changes nothing) when the player has no Undo Paws left. */
    public boolean consume() {
        if (balance <= 0) return false;
        balance--;
        totalUsed++;
        return true;
    }
}
