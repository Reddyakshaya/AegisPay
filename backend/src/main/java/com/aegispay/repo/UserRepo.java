package com.aegispay.repo;

import com.aegispay.model.UserProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface UserRepo extends JpaRepository<UserProfile, Long> {
    Optional<UserProfile> findByUserId(String userId);
}