package com.college.productmanagement.service;

import com.college.productmanagement.dto.user.UserResponse;
import com.college.productmanagement.entity.Role;
import com.college.productmanagement.entity.User;
import com.college.productmanagement.entity.enums.RoleName;
import com.college.productmanagement.exception.BadRequestException;
import com.college.productmanagement.exception.ResourceNotFoundException;
import com.college.productmanagement.repository.RoleRepository;
import com.college.productmanagement.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;

    public UserService(UserRepository userRepository, RoleRepository roleRepository) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
    }

    @Transactional(readOnly = true)
    public UserResponse getProfile(Long userId) {
        return toResponse(findUserOrThrow(userId));
    }

    @Transactional(readOnly = true)
    public List<UserResponse> getAllUsers() {
        return userRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public UserResponse getUserById(Long userId) {
        return toResponse(findUserOrThrow(userId));
    }

    @Transactional
    public UserResponse updateUserRole(Long targetUserId, RoleName newRoleName, Long actingAdminId) {
        User user = findUserOrThrow(targetUserId);
        if (targetUserId.equals(actingAdminId) && newRoleName != RoleName.SUPER_ADMIN) {
            throw new BadRequestException("SUPER_ADMIN cannot demote their own account");
        }
        Role role = roleRepository.findByName(newRoleName)
                .orElseThrow(() -> new ResourceNotFoundException("Role not found: " + newRoleName));
        user.setRole(role);
        return toResponse(userRepository.save(user));
    }

    @Transactional
    public UserResponse updateUserStatus(Long targetUserId, boolean enabled, Long actingAdminId) {
        User user = findUserOrThrow(targetUserId);
        if (targetUserId.equals(actingAdminId) && !enabled) {
            throw new BadRequestException("SUPER_ADMIN cannot disable their own account");
        }
        user.setEnabled(enabled);
        return toResponse(userRepository.save(user));
    }

    public User findUserOrThrow(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + userId));
    }

    public UserResponse toResponse(User user) {
        return new UserResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                user.getRole().getName(),
                user.isEnabled(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }
}
