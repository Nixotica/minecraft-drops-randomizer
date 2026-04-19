package com.nixotica.randomizer.team;

import java.util.Set;
import java.util.UUID;

public class Team {
    private final String name;
    private final Set<UUID> members;

    public Team(String name, Set<UUID> members) {
        this.name = name;
        this.members = members;
    }

    public String name() { return name; }
    public Set<UUID> members() { return members; }
}
