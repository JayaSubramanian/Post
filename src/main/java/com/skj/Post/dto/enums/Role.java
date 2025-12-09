package com.skj.Post.dto.enums;

import lombok.Getter;

@Getter
public enum Role {
    USER("USER", "Regular user role"),
    ADMIN("ADMIN", "Administrator role");

    private final String name;
    private final String description;

    Role(String name, String description) {
        this.name = name;
        this.description = description;
    }
}
