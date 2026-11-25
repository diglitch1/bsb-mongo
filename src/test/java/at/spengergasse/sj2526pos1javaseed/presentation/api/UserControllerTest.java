package at.spengergasse.sj2526pos1javaseed.presentation.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import at.spengergasse.sj2526pos1javaseed.commands.CreateUserCommand;
import at.spengergasse.sj2526pos1javaseed.commands.PatchUserCommand;
import at.spengergasse.sj2526pos1javaseed.commands.UpdateUserCommand;
import at.spengergasse.sj2526pos1javaseed.domain.User;
import at.spengergasse.sj2526pos1javaseed.domain.Username;
import at.spengergasse.sj2526pos1javaseed.dtos.UserDto;
import at.spengergasse.sj2526pos1javaseed.exceptions.UserNotFoundException;
import at.spengergasse.sj2526pos1javaseed.mappers.UserMapper;
import at.spengergasse.sj2526pos1javaseed.presentation.assembler.UserModelAssembler;
import at.spengergasse.sj2526pos1javaseed.services.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.PagedModel;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@Import({GlobalControllerAdvice.class})
@WebMvcTest(UserController.class)
@AutoConfigureMockMvc(addFilters = false)
public class UserControllerTest {
    @MockitoBean
    private UserService userService;

    @MockitoBean
    private UserMapper userMapper;

    @MockitoBean
    private UserModelAssembler assembler;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void setupMapper() {
        when(userMapper.toDto(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            return new UserDto(user.getId(), user.getUsername().username());
        });

        when(assembler.toModel(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            return EntityModel.of(
                    new UserDto(user.getId(), user.getUsername().username()),
                    org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo(
                                    org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn(
                                                    UserController.class)
                                            .getById(user.getId()))
                            .withSelfRel());
        });

        when(assembler.toPagedModel(any(), any(), any())).thenAnswer(invocation -> {
            Page<User> users = invocation.getArgument(0);

            var content = users.getContent().stream()
                    .map(user -> EntityModel.of(
                            new UserDto(user.getId(), user.getUsername().username())))
                    .toList();

            return PagedModel.of(
                    content,
                    new PagedModel.PageMetadata(
                            users.getSize(), users.getNumber(), users.getTotalElements(), users.getTotalPages()));
        });
    }

    @Test
    void can_create_user() throws Exception {
        var user = User.builder().id(1L).username(new Username("testuser")).build();

        when(userService.create(any(CreateUserCommand.class))).thenReturn(user);

        var cmd = new CreateUserCommand("testuser");

        mockMvc.perform(post("/api/users")
                        .header("Accept", "application/hal+json")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsBytes(cmd)))
                .andExpect(status().isCreated())
                .andExpect(header().stringValues("Content-Type", "application/hal+json"))
                .andExpect(jsonPath("$.id").value(1L))
                .andExpect(jsonPath("$.username").value("testuser"))
                .andDo(print());

        verify(userService).create(any());
    }

    @Test
    void can_fetch_user_by_id() throws Exception {
        var user = User.builder().id(1L).username(new Username("testuser")).build();

        when(userService.getById(1L)).thenReturn(user);

        mockMvc.perform(get("/api/users/1").header("Accept", "application/hal+json"))
                .andExpect(status().isOk())
                .andExpect(header().stringValues("Content-Type", "application/hal+json"))
                .andExpect(jsonPath("$.id").value(1L))
                .andExpect(jsonPath("$.username").value("testuser"))
                .andExpect(jsonPath("$._links.self.href").exists())
                .andDo(print());

        verify(userService).getById(1L);
    }

    @Test
    void can_fetch_user_by_username() throws Exception {
        var user = User.builder().id(2L).username(new Username("testuser")).build();

        when(userService.findByUsername("testuser")).thenReturn(user);

        mockMvc.perform(get("/api/users/by-username/testuser").header("Accept", "application/hal+json"))
                .andExpect(status().isOk())
                .andExpect(header().stringValues("Content-Type", "application/hal+json"))
                .andExpect(jsonPath("$.id").value(2L))
                .andExpect(jsonPath("$.username").value("testuser"))
                .andDo(print());

        verify(userService).findByUsername("testuser");
    }

    @Test
    void can_update_user() throws Exception {
        var user = User.builder().id(1L).username(new Username("newname")).build();

        when(userService.update(any(Long.class), any(UpdateUserCommand.class))).thenReturn(user);

        var cmd = new UpdateUserCommand("newname");

        mockMvc.perform(put("/api/users/1")
                        .header("Accept", "application/hal+json")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsBytes(cmd)))
                .andExpect(status().isOk())
                .andExpect(header().stringValues("Content-Type", "application/hal+json"))
                .andExpect(jsonPath("$.id").value(1L))
                .andExpect(jsonPath("$.username").value("newname"))
                .andDo(print());

        verify(userService).update(any(), any());
    }

    @Test
    void can_patch_user() throws Exception {
        var user = User.builder().id(1L).username(new Username("patched")).build();

        when(userService.patch(any(Long.class), any(PatchUserCommand.class))).thenReturn(user);

        var cmd = new PatchUserCommand("patched");

        mockMvc.perform(patch("/api/users/1")
                        .header("Accept", "application/hal+json")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsBytes(cmd)))
                .andExpect(status().isOk())
                .andExpect(header().stringValues("Content-Type", "application/hal+json"))
                .andExpect(jsonPath("$.id").value(1L))
                .andExpect(jsonPath("$.username").value("patched"))
                .andDo(print());

        verify(userService).patch(any(), any());
    }

    @Test
    void can_delete_user() throws Exception {
        mockMvc.perform(delete("/api/users/1"))
                .andExpect(status().isNoContent())
                .andDo(print());

        verify(userService).delete(1L);
    }

    @Test
    void create_invalid_user() throws Exception {
        var cmd = new CreateUserCommand("");

        mockMvc.perform(post("/api/users")
                        .header("Accept", "application/hal+json")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsBytes(cmd)))
                .andExpect(status().isBadRequest())
                .andDo(print());
    }

    @Test
    void get_user_not_found() throws Exception {
        when(userService.getById(99L)).thenThrow(new UserNotFoundException("User not found"));

        mockMvc.perform(get("/api/users/99").header("Accept", "application/hal+json"))
                .andExpect(status().isNotFound())
                .andDo(print());

        verify(userService).getById(99L);
    }

    @Test
    void update_invalid_user() throws Exception {
        var cmd = new UpdateUserCommand("");

        mockMvc.perform(put("/api/users/1")
                        .header("Accept", "application/hal+json")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsBytes(cmd)))
                .andExpect(status().isBadRequest())
                .andDo(print());
    }

    @Test
    void patch_user_not_found() throws Exception {
        when(userService.patch(any(Long.class), any(PatchUserCommand.class)))
                .thenThrow(new UserNotFoundException("User not found"));

        var cmd = new PatchUserCommand("patched");

        mockMvc.perform(patch("/api/users/99")
                        .header("Accept", "application/hal+json")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsBytes(cmd)))
                .andExpect(status().isNotFound())
                .andDo(print());

        verify(userService).patch(any(Long.class), any());
    }

    @Test
    void delete_user_not_found() throws Exception {
        doThrow(new UserNotFoundException("User not found")).when(userService).delete(99L);

        mockMvc.perform(delete("/api/users/99"))
                .andExpect(status().isNotFound())
                .andDo(print());

        verify(userService).delete(99L);
    }

    @Test
    void can_search_users_with_paging() throws Exception {

        var user = User.builder().id(1L).username(new Username("lara")).build();

        Page<User> page = new PageImpl<>(List.of(user), PageRequest.of(0, 5), 1);

        when(userService.search(any(String.class), any())).thenReturn(page);

        mockMvc.perform(get("/api/users/search/lara")
                        .param("page", "0")
                        .param("size", "5")
                        .header("Accept", "application/hal+json"))
                .andExpect(status().isOk())
                .andExpect(header().stringValues("Content-Type", "application/hal+json"))
                .andExpect(jsonPath("$._embedded.userDtoList[0].id").value(1L))
                .andExpect(jsonPath("$._embedded.userDtoList[0].username").value("lara"))
                .andExpect(jsonPath("$.page.size").value(5))
                .andExpect(jsonPath("$.page.number").value(0))
                .andDo(print());

        verify(userService).search(any(), any());
    }
}
