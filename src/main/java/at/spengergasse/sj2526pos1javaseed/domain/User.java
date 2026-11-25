package at.spengergasse.sj2526pos1javaseed.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Builder
@Setter
@Getter
@Entity
@Table(name = "users")
@NoArgsConstructor
@AllArgsConstructor
public class User {
    @Id
    @GeneratedValue
    private Long id;

    @NotNull
    @Embedded
    @Column(unique = true)
    private Username username;
    // auth via openid-connect => no hashed password

    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL)
    @Builder.Default // we usually never want to set profiles when a user is created
    private List<Profile> profiles = new ArrayList<Profile>();

    @OneToMany(mappedBy = "freezer")
    @Builder.Default
    private List<Profile> freezes = new ArrayList<Profile>();

    // private List<Response> responses;
    // private List<Request> requests;

    public static boolean sameIdentity(User a, User b) {
        if (a == b) {
            return true;
        }
        if (a == null || b == null) {
            return false;
        }
        if (a.getId() == null || b.getId() == null) {
            return false;
        }
        return a.getId().equals(b.getId());
    }
}
