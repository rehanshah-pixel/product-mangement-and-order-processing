package com.college.productmanagement.repository;

import com.college.productmanagement.entity.Role;
import com.college.productmanagement.entity.enums.RoleName;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RoleRepository extends JpaRepository<Role, Long> {
    Optional<Role> findByName(RoleName name);
}
