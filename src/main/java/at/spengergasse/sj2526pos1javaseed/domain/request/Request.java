package at.spengergasse.sj2526pos1javaseed.domain.request;

import at.spengergasse.sj2526pos1javaseed.domain.Profile;
import at.spengergasse.sj2526pos1javaseed.domain.User;
import at.spengergasse.sj2526pos1javaseed.domain.response.ResponseDecision;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.jpa.domain.AbstractPersistable;

@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@Getter
@Setter
public class Request extends AbstractPersistable<Long> {
    @ManyToOne
    @JoinColumn(name = "sender_id", foreignKey = @ForeignKey(name = "FKRequestSender"))
    private User sender;

    @ManyToOne
    @JoinColumn(name = "receiver_id", foreignKey = @ForeignKey(name = "FKRequestReceiver"))
    private User receiver;

    @ManyToOne
    @JoinColumn(name = "set_id", foreignKey = @ForeignKey(name = "FKRequestSet"))
    private Profile profile;

    private String reason;

    @Column(name = "decision")
    private ResponseDecision decision;

    public boolean isEditRequest() {
        return this instanceof EditRequest;
    }

    public boolean isLockSetRequest() {
        return this instanceof LockSetRequest;
    }
}
