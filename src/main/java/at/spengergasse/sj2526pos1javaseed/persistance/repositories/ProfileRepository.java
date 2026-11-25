package at.spengergasse.sj2526pos1javaseed.persistance.repositories;

import at.spengergasse.sj2526pos1javaseed.domain.Profile;
import at.spengergasse.sj2526pos1javaseed.domain.Profile.ProfileId;
import at.spengergasse.sj2526pos1javaseed.domain.User;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ProfileRepository extends JpaRepository<Profile, ProfileId> {
    Slice<Profile> findByUser(Pageable pageable, User user);
}
