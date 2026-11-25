package at.spengergasse.sj2526pos1javaseed.persistance.repositories;

import at.spengergasse.sj2526pos1javaseed.domain.User;
import at.spengergasse.sj2526pos1javaseed.domain.Username;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    User findByUsername(Username username);

    Page<User> findByUsernameUsernameContainingIgnoreCase(String term, Pageable pageable);
}
