package com.example.backend.users.application;

import com.example.backend.common.exception.InternalTechnicalException;
import com.example.backend.common.util.PasswordGenerator;
import com.example.backend.users.api.dto.UserRequest;
import com.example.backend.users.api.dto.UserResponse;
import com.example.backend.users.api.mapper.UserMapper;
import com.example.backend.users.application.event.UserCreatedEvent;
import com.example.backend.users.domain.exception.UserAlreadyExistsException;
import com.example.backend.users.domain.exception.UserNotFoundException;
import com.example.backend.users.domain.model.Role;
import com.example.backend.users.domain.model.User;
import com.example.backend.users.domain.repository.RoleRepository;
import com.example.backend.users.domain.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;
    private final PasswordGenerator passwordGenerator;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    public UserResponse createUser(UserRequest userRequest) {
        log.info("Creating new user with email: {}", userRequest.getEmail());

        if (userRepository.existsByEmail(userRequest.getEmail())) {
            throw new UserAlreadyExistsException("Email already taken");
        }

        User user = userMapper.toEntity(userRequest);

        String rawPassword = passwordGenerator.generate(8);
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setForcePasswordChange(true);
        user.setActive(true);

        Set<Role> roles = userRequest.getRoles().stream()
                .map(roleName -> roleRepository.findByName(roleName)
                        .orElseThrow(() -> new InternalTechnicalException
                                ("Critical error: Role " + roleName + " not found")))
                .collect(Collectors.toSet());
        user.setRoles(roles);

        User savedUser = userRepository.saveAndFlush(user);

        eventPublisher.publishEvent(new UserCreatedEvent(
                savedUser.getId(),
                savedUser.getEmail(),
                rawPassword
        ));

        log.info("User created successfully: {}", user.getEmail());

        return userMapper.toResponse(savedUser);
    }

    @Override
    @Transactional
    public void deleteUserById(UUID id) {
        log.info("Deactivating user with ID: {}", id);

        User user = findUserOrThrow(id);

        userRepository.delete(user);

        log.info("User {} has been successfully deactivated", id);
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getUserById(UUID id) {
        log.info("Getting user with ID: {}", id);

        User user = findUserOrThrow(id);

        return userMapper.toResponse(user);
    }

    @Override
    @Transactional
    public UserResponse updateUserById(UUID id, UserRequest userRequest) {
        log.info("Updating user with ID: {}", id);

        User user = findUserOrThrow(id);

        userRepository.findByEmail(userRequest.getEmail())
                .ifPresent(existingUser -> {
                    if (!existingUser.getId().equals(id)) {
                        throw new UserAlreadyExistsException("Email already taken by another user");
                    }
                });

        Set<Role> newRoles = userRequest.getRoles().stream()
                .map(roleName -> roleRepository.findByName(roleName)
                        .orElseThrow(() -> new InternalTechnicalException("Role " + roleName + " not found")))
                .collect(Collectors.toSet());

        user.getRoles().clear();
        user.getRoles().addAll(newRoles);

        userMapper.updateUser(userRequest, user);

        User updatedUser = userRepository.save(user);
        log.info("User {} successfully updated", id);

        return userMapper.toResponse(updatedUser);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<UserResponse> getAllUsers(Pageable pageable) {
        log.info("Getting users page: {}, size: {}", pageable.getPageNumber(), pageable.getPageSize());

        Page<User> users = userRepository.findAllWithRoles(pageable);

        return users.map(userMapper::toResponse);
    }

    private User findUserOrThrow(UUID id) {
        return userRepository.findById(id)
                .orElseThrow(() -> {
                    log.warn("User with ID {} not found", id);
                    return new UserNotFoundException("User not found");
                });
    }
}
