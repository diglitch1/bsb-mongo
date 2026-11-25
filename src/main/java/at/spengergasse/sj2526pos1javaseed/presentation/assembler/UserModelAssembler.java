package at.spengergasse.sj2526pos1javaseed.presentation.assembler;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.afford;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import at.spengergasse.sj2526pos1javaseed.domain.User;
import at.spengergasse.sj2526pos1javaseed.dtos.UserDto;
import at.spengergasse.sj2526pos1javaseed.mappers.UserMapper;
import at.spengergasse.sj2526pos1javaseed.presentation.api.UserController;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.PagedModel;
import org.springframework.hateoas.server.RepresentationModelAssembler;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class UserModelAssembler implements RepresentationModelAssembler<User, EntityModel<UserDto>> {

    private final UserMapper userMapper;

    @Override
    public EntityModel<UserDto> toModel(User user) {
        Long id = user.getId();

        var self = linkTo(methodOn(UserController.class).getById(id))
                .withSelfRel()
                .andAffordance(afford(methodOn(UserController.class).update(id, null)))
                .andAffordance(afford(methodOn(UserController.class).patch(id, null)))
                .andAffordance(afford(methodOn(UserController.class).delete(id)));

        var search = linkTo(
                        methodOn(UserController.class).search(user.getUsername().username(), Pageable.unpaged()))
                .withRel("search");

        return EntityModel.of(userMapper.toDto(user), self, search);
    }

    public PagedModel<EntityModel<UserDto>> toPagedModel(Page<User> users, String searchTerm, Pageable pageable) {
        var models = users.map(this::toModel);

        return PagedModel.of(
                models.getContent(),
                new PagedModel.PageMetadata(
                        users.getSize(), users.getNumber(), users.getTotalElements(), users.getTotalPages()),
                linkTo(methodOn(UserController.class).search(searchTerm, null))
                        .withSelfRel()
                        .andAffordance(afford(methodOn(UserController.class).create(null))));
    }
}
