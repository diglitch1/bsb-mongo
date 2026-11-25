package at.spengergasse.sj2526pos1javaseed.services;

import at.spengergasse.sj2526pos1javaseed.commands.CreateUserCommand;
import at.spengergasse.sj2526pos1javaseed.commands.PatchUserCommand;
import at.spengergasse.sj2526pos1javaseed.commands.UpdateUserCommand;
import at.spengergasse.sj2526pos1javaseed.domain.User;
import at.spengergasse.sj2526pos1javaseed.domain.Username;
import at.spengergasse.sj2526pos1javaseed.exceptions.UserNotFoundException;
import at.spengergasse.sj2526pos1javaseed.persistance.repositories.UserRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@RequiredArgsConstructor
@Service
@Transactional(readOnly = true)
public class UserService {
    private final UserRepository userRepository;

    @Transactional
    public User create(@Valid @NotNull CreateUserCommand command) {
        log.debug("Creating user with username='{}'", command.username());

        var user = User.builder().username(new Username(command.username())).build();

        var saved = userRepository.save(user);
        log.info("Created user with id={}", saved.getId());

        return saved;
    }

    public User getReference(Long id) {
        log.trace("Getting user reference for id={}", id);
        return userRepository.getReferenceById(id);
    }

    public User getById(Long id) {
        log.trace("Getting user by id={}", id);
        return userRepository.findById(id).orElseThrow(() -> new UserNotFoundException("User not found: " + id));
    }

    public User findByUsername(String username) {
        log.trace("Finding user by username='{}'", username);
        return userRepository.findByUsername(new Username(username));
    }

    public Page<User> search(String usernameSearchTerm, Pageable pageable) {
        log.trace("Searching users with term='{}'", usernameSearchTerm);
        return userRepository.findByUsernameUsernameContainingIgnoreCase(usernameSearchTerm, pageable);
    }

    public Page<User> list(Pageable pageable) {
        log.trace("Listing users");
        return userRepository.findAll(pageable);
    }

    @Transactional
    public User update(Long id, UpdateUserCommand command) {
        log.debug("Updating user id={}", id);

        var user = userRepository.findById(id).orElseThrow(() -> new UserNotFoundException("User not found: " + id));

        user.setUsername(new Username(command.username()));

        return userRepository.save(user);
    }

    @Transactional
    public User patch(Long id, PatchUserCommand command) {
        log.debug("Patching user id={}", id);

        var user = userRepository.findById(id).orElseThrow(() -> new UserNotFoundException("User not found: " + id));

        if (command.username() != null) {
            user.setUsername(new Username(command.username()));
        }

        return userRepository.save(user);
    }

    @Transactional
    public void delete(Long id) {
        log.debug("Deleting user id={}", id);

        if (!userRepository.existsById(id)) {
            throw new UserNotFoundException("User not found: " + id);
        }

        userRepository.deleteById(id);
    }
}
