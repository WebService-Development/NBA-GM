package com.nbagm.dto;

import com.nbagm.entity.Role;
import com.nbagm.entity.User;

public record UserResponse(Long id, String username, Role role) {
    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getUsername(), user.getRole());
    }
}
