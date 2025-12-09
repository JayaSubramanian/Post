package com.skj.Post.service.interfaces;

import com.skj.Post.dto.enums.Role;
import com.skj.Post.dto.request.RegisterRequest;
import com.skj.Post.dto.response.UserResponse;
import com.skj.Post.entity.User;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.List;

public interface UserService {
    UserDetails loadUserByUsername(String username);
    User registerUser(RegisterRequest request, Role role);
    List<UserResponse> getAllUsers();
    UserResponse getUserById(Long id);
    UserResponse getUserByUsername(String username);
    void deactivateUser(Long id);
    void activateUser(Long id);

}
