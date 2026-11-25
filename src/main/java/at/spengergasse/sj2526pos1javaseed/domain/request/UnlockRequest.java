package at.spengergasse.sj2526pos1javaseed.domain.request;

import jakarta.persistence.Entity;
import java.net.URL;
import lombok.Getter;

@Entity
@Getter
public class UnlockRequest extends Request {
    private URL url;
}
