package at.spengergasse.sj2526pos1javaseed.presentation.assembler;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.afford;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import at.spengergasse.sj2526pos1javaseed.domain.Profile;
import at.spengergasse.sj2526pos1javaseed.dtos.ShallowProfileDto;
import at.spengergasse.sj2526pos1javaseed.mappers.ShallowProfileMapper;
import at.spengergasse.sj2526pos1javaseed.presentation.api.ProfileController;
import lombok.RequiredArgsConstructor;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.server.RepresentationModelAssembler;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ProfileModelAssembler implements RepresentationModelAssembler<Profile, EntityModel<ShallowProfileDto>> {
    private final ShallowProfileMapper mapper;

    @Override
    public EntityModel<ShallowProfileDto> toModel(Profile entity) {
        var dto = mapper.toDto(entity);

        var self = linkTo(methodOn(ProfileController.class)
                        .getSingle(entity.getId().id()))
                .withSelfRel();

        var collection = linkTo(methodOn(ProfileController.class).list(null, null))
                .withRel("user-profiles")
                .andAffordance(afford(methodOn(ProfileController.class).create(null)));

        return EntityModel.of(dto, self, collection);
    }
}
