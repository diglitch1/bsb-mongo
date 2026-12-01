package at.spengergasse.sj2526pos1javaseed.presentation.api;

import at.spengergasse.sj2526pos1javaseed.persistance.mongo.MatchEmb;
import at.spengergasse.sj2526pos1javaseed.persistance.mongo.ProfileEmb;
import at.spengergasse.sj2526pos1javaseed.persistance.mongo.RequestEmb;
import at.spengergasse.sj2526pos1javaseed.persistance.mongo.UserDocument;
import at.spengergasse.sj2526pos1javaseed.persistance.mongo.UserDocumentRepository;
import at.spengergasse.sj2526pos1javaseed.persistance.mongo.UserRef;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/dashboard/mongo/demo")
@RequiredArgsConstructor
public class MongoDemoController {

    private final MongoTemplate mongo;
    private final UserDocumentRepository users;

    @PostMapping
    public synchronized List<UserDocument> createDemo(
            HttpServletRequest request, @RequestHeader("X-BSB-Dashboard") String dashboardHeader) {

        if (!"1".equals(dashboardHeader) || !isLoopback(request.getRemoteAddr())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only available on the local dashboard");
        }

        long deniId = System.currentTimeMillis();

        while (users.existsById(deniId) || users.existsById(deniId + 1)) {
            deniId += 2;
        }

        long diviId = deniId + 1;

        UserRef deniRef = new UserRef(deniId, "deni_demo");
        UserRef diviRef = new UserRef(diviId, "divi_demo");

        UserDocument deni = new UserDocument(
                deniId,
                "deni_demo",
                List.of(
                        new ProfileEmb(
                                deniId + 100,
                                "https://example.org/blocked",
                                diviRef,
                                List.of(
                                        new MatchEmb("BlackList", "youtube\\.com"),
                                        new MatchEmb("WhiteList", "schule\\.at")),
                                List.of(new RequestEmb(
                                        deniId + 300,
                                        "Edit",
                                        deniRef,
                                        diviRef,
                                        "Bitte Regel freigeben",
                                        null,
                                        new MatchEmb("WhiteList", "schule\\.at"),
                                        null))),
                        new ProfileEmb(
                                deniId + 101,
                                "https://example.org/redirect",
                                null,
                                List.of(new MatchEmb("BlackList", "social\\.example")),
                                List.of())));

        UserDocument divi = new UserDocument(
                diviId,
                "divi_demo",
                List.of(new ProfileEmb(
                        diviId + 100,
                        "https://example.org/allowed",
                        deniRef,
                        List.of(new MatchEmb("WhiteList", "spengergasse\\.at")),
                        List.of(new RequestEmb(
                                diviId + 300,
                                "LockSet",
                                diviRef,
                                deniRef,
                                "Bitte Sperre setzen",
                                "Accept",
                                null,
                                null)))));

        mongo.insert(deni);
        mongo.insert(divi);

        return List.of(deni, divi);
    }

    private static boolean isLoopback(String address) {
        return "127.0.0.1".equals(address) || "::1".equals(address) || "0:0:0:0:0:0:0:1".equals(address);
    }
}
