package at.spengergasse.sj2526pos1javaseed.persistance.repositories;

import at.spengergasse.sj2526pos1javaseed.domain.User;
import at.spengergasse.sj2526pos1javaseed.domain.request.Request;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RequestRepository extends JpaRepository<Request, Long> {
    List<Request> findBySender(User sender);

    List<Request> findByReceiver(User receiver);

    List<Request> findBySenderAndReceiver(User sender, User receiver);
}
