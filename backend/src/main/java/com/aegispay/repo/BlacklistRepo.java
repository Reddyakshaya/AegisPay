package com.aegispay.repo;

import com.aegispay.model.BlacklistEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface BlacklistRepo extends JpaRepository<BlacklistEntry, Long> {
    Optional<BlacklistEntry> findByValue(String value);
}