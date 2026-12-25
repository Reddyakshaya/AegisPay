package com.aegispay.repo;

import com.aegispay.model.TransactionLog;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;
import java.util.List;

public interface TxRepo extends JpaRepository<TransactionLog, Long> {
    int countByUserIdAndCreatedAtAfter(String userId, LocalDateTime t);
    List<TransactionLog> findTop50ByOrderByCreatedAtDesc();
}