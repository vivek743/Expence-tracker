package vbs.com.expensetracker.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vbs.com.expensetracker.entity.AppUser;
import java.util.Optional;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {
    Optional<AppUser> findByEmail(String email);
    boolean existsByEmail(String email);
}
