package at.spengergasse.sj2526pos1javaseed.persistance.repositories;

import static org.assertj.core.api.Assertions.assertThat;

import at.spengergasse.sj2526pos1javaseed.TestContainersConfiguration;
import at.spengergasse.sj2526pos1javaseed.domain.User;
import at.spengergasse.sj2526pos1javaseed.domain.Username;
import at.spengergasse.sj2526pos1javaseed.domain.request.Request;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import(TestContainersConfiguration.class)
class RequestRepositoryTest {

    @Autowired
    RequestRepository requestRepository;

    @Autowired
    UserRepository userRepository;

    @Test
    void save_request() {
        var alice = userRepository.save(
                User.builder().username(new Username("alice")).build());
        var bob =
                userRepository.save(User.builder().username(new Username("bob")).build());

        // save a request from alice --> bob
        var r = Request.builder()
                .sender(alice)
                .receiver(bob)
                .reason("please unlock tiktok")
                .build();

        var saved = requestRepository.saveAndFlush(r);

        assertThat(saved.getId()).isNotNull();
    }

    @Test
    void can_find_requests() {
        var alice = userRepository.save(
                User.builder().username(new Username("alice")).build());
        var bob =
                userRepository.save(User.builder().username(new Username("bob")).build());

        // save a request from alice --> bob
        var r = Request.builder()
                .sender(alice)
                .receiver(bob)
                .reason("please unlock tiktok")
                .build();

        var saved = requestRepository.saveAndFlush(r);

        // --> using findBySender
        var sentByAlice = requestRepository.findBySender(alice);
        assertThat(sentByAlice).extracting(Request::getId).contains(saved.getId());

        // --> using findByReceiver
        var receivedByBob = requestRepository.findByReceiver(bob);
        assertThat(receivedByBob).extracting(Request::getId).contains(saved.getId());

        // --> using findBySenderAndReceiver
        var between = requestRepository.findBySenderAndReceiver(alice, bob);
        assertThat(between).hasSize(1);
    }
}
