package at.spengergasse.sj2526pos1javaseed.domain;

import jakarta.persistence.Embeddable;
import java.util.Objects;
import java.util.regex.Pattern;

@Embeddable
public record Username(String username) {
    static final Pattern PATTERN = Pattern.compile("[a-z]([-_]?[a-z0-9]){2,25}");

    public Username {
        Objects.requireNonNull(username, "username");
        username = username.toLowerCase();

        if (!PATTERN.matcher(username).matches()) {
            throw new IllegalArgumentException("Invalid username: " + username);
        }
    }

    @Override
    public String toString() {
        return username;
    }
}
