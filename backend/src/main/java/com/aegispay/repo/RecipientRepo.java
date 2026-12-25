package com.aegispay.repo;

import com.aegispay.model.RecipientProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface RecipientRepo extends JpaRepository<RecipientProfile, Long> {
    Optional<RecipientProfile> findByUpiId(String upiId);
}