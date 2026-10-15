package com.example.backend.users.application;

import com.example.backend.users.api.dto.UserRequest;
import com.example.backend.users.api.dto.UserResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface UserService {

    UserResponse createUser(UserRequest userRequest);

    void deleteUserById(UUID id);

    UserResponse getUserById(UUID id);

    UserResponse updateUserById(UUID id, @Valid UserRequest userRequest);

    Page<UserResponse> getAllUsers(Pageable pageable);
}
