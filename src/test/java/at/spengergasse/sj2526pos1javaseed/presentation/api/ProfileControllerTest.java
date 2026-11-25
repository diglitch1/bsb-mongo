package at.spengergasse.sj2526pos1javaseed.presentation.api;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import at.spengergasse.sj2526pos1javaseed.commands.CreateProfileCommand;
import at.spengergasse.sj2526pos1javaseed.commands.ListProfileCommand;
import at.spengergasse.sj2526pos1javaseed.domain.Profile;
import at.spengergasse.sj2526pos1javaseed.domain.User;
import at.spengergasse.sj2526pos1javaseed.domain.Username;
import at.spengergasse.sj2526pos1javaseed.domain.match.Match;
import at.spengergasse.sj2526pos1javaseed.domain.match.MatchType;
import at.spengergasse.sj2526pos1javaseed.mappers.ShallowProfileMapperImpl;
import at.spengergasse.sj2526pos1javaseed.mappers.UserMapperImpl;
import at.spengergasse.sj2526pos1javaseed.presentation.assembler.ProfileModelAssembler;
import at.spengergasse.sj2526pos1javaseed.services.ProfileService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.SliceImpl;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ProfileController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({ProfileModelAssembler.class, ShallowProfileMapperImpl.class, UserMapperImpl.class})
public class ProfileControllerTest {
    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @MockitoBean
    ProfileService profileService;

    @Test
    public void createValidProfileReturns200() throws Exception {
        CreateProfileCommand command = new CreateProfileCommand(1L, 2L, new ArrayList<>(), "example.com");
        var profile = Profile.builder()
                .id(new Profile.ProfileId(60L))
                .freezer(User.builder().username(new Username("albert123")).build())
                .build();

        when(profileService.create(command)).thenReturn(profile);
        mockMvc.perform(post("/api/profiles")
                        .content(
                                """
                                        {
                                          "userId": 1,
                                          "freezerId": 2,
                                          "redirect": "example.com",
                                          "matches": []
                                        }
                                        """)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(60L))
                .andExpect(jsonPath("$.freezer.username").value("albert123"));

        verify(profileService).create(command);
    }

    @Test
    public void createProfileEmptyBodyReturns400() throws Exception {
        mockMvc.perform(post("/api/profiles").content("").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
    }

    @Test
    public void listProfilesReturns200() throws Exception {
        var owner = User.builder().id(1L).username(new Username("testuser")).build();
        var profile = Profile.builder()
                .id(new Profile.ProfileId(60L))
                .user(owner)
                .redirect("example.com")
                .matches(List.of())
                .build();

        when(profileService.listByUser(PageRequest.of(0, 20), 1L))
                .thenReturn(new SliceImpl<>(List.of(profile), PageRequest.of(0, 20), false));

        mockMvc.perform(get("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(new ListProfileCommand(1L))))
                .andExpect(status().isOk());

        verify(profileService).listByUser(PageRequest.of(0, 20), 1L);
    }

    @Test
    public void listProfilesEmptyBodyReturns400() throws Exception {
        mockMvc.perform(get("/api/profiles").content("").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
    }

    @Test
    public void getSingleProfileReturns200() throws Exception {
        var owner = User.builder().id(1L).username(new Username("testuser")).build();
        var freezer = User.builder().id(2L).username(new Username("freezer")).build();
        var profile = Profile.builder()
                .id(new Profile.ProfileId(60L))
                .user(owner)
                .freezer(freezer)
                .redirect("example.com")
                .matches(List.of(new Match(java.util.regex.Pattern.compile(".*\\.tiktok\\.com"), MatchType.BlackList)))
                .build();

        when(profileService.getByReference(60L)).thenReturn(profile);

        mockMvc.perform(get("/api/profiles/60").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(60L))
                .andExpect(jsonPath("$.freezer.username").value("freezer"));

        verify(profileService).getByReference(60L);
    }
}
