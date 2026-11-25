package at.spengergasse.sj2526pos1javaseed.services;

import static org.assertj.core.api.Assumptions.assumeThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import at.spengergasse.sj2526pos1javaseed.commands.CreateUserCommand;
import at.spengergasse.sj2526pos1javaseed.commands.PatchUserCommand;
import at.spengergasse.sj2526pos1javaseed.commands.UpdateUserCommand;
import at.spengergasse.sj2526pos1javaseed.domain.User;
import at.spengergasse.sj2526pos1javaseed.domain.Username;
import at.spengergasse.sj2526pos1javaseed.exceptions.UserNotFoundException;
import at.spengergasse.sj2526pos1javaseed.persistance.repositories.UserRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.AdditionalAnswers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private UserService userService;

    @BeforeEach
    void setup() {
        assumeThat(userRepository).isNotNull();
        assumeThat(userService).isNotNull();
    }

    @Test
    void can_create_with_valid_data() {
        var cmd = new CreateUserCommand("lara");

        when(userRepository.save(any(User.class))).thenAnswer(AdditionalAnswers.returnsFirstArg());

        var user = userService.create(cmd);

        assertNotNull(user);
        verify(userRepository, times(1)).save(any());
    }

    @Test
    void can_find_by_username() {
        var user = User.builder().username(new Username("lara")).build();

        when(userRepository.findByUsername(any(Username.class))).thenReturn(user);

        var result = userService.findByUsername("lara");

        assertNotNull(result);
        verify(userRepository).findByUsername(any(Username.class));
    }

    @Test
    void can_search_users() {
        var pageable = PageRequest.of(0, 10);
        var user = User.builder().username(new Username("lara")).build();

        when(userRepository.findByUsernameUsernameContainingIgnoreCase("la", pageable))
                .thenReturn(new PageImpl<>(List.of(user), pageable, 1));

        var result = userService.search("la", pageable);

        assertNotNull(result);
        verify(userRepository).findByUsernameUsernameContainingIgnoreCase("la", pageable);
    }

    @Test
    void get_by_id_throws_when_missing() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(UserNotFoundException.class, () -> userService.getById(99L));

        verify(userRepository).findById(99L);
    }

    @Test
    void can_delete_user() {
        when(userRepository.existsById(1L)).thenReturn(true);

        userService.delete(1L);

        verify(userRepository).deleteById(1L);
    }

    @Test
    void delete_throws_when_missing() {
        when(userRepository.existsById(99L)).thenReturn(false);

        assertThrows(UserNotFoundException.class, () -> userService.delete(99L));

        verify(userRepository).existsById(99L);
    }

    @Test
    void can_update_user() {
        var user = User.builder().username(new Username("old")).build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(AdditionalAnswers.returnsFirstArg());

        var cmd = new UpdateUserCommand("new");

        var updated = userService.update(1L, cmd);

        assertNotNull(updated);
        verify(userRepository).findById(1L);
        verify(userRepository).save(any());
    }

    @Test
    void can_patch_user() {
        var user = User.builder().username(new Username("old")).build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(AdditionalAnswers.returnsFirstArg());

        var cmd = new PatchUserCommand("patched");

        var patched = userService.patch(1L, cmd);

        assertNotNull(patched);
        verify(userRepository).findById(1L);
        verify(userRepository).save(any());
    }

    @Test
    void can_patch_user_without_username_change() {
        var user = User.builder().username(new Username("old")).build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(AdditionalAnswers.returnsFirstArg());

        var cmd = new PatchUserCommand(null);

        var patched = userService.patch(1L, cmd);

        assertNotNull(patched);
        assertEquals("old", patched.getUsername().username());
        verify(userRepository).findById(1L);
        verify(userRepository).save(any());
    }
}
