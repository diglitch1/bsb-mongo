package at.spengergasse.sj2526pos1javaseed;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.data.mongodb.repository.config.EnableMongoRepositories;

@SpringBootApplication
// JPA and MongoDB are both on the classpath: tell Spring Data which repositories belong to which store
@EnableJpaRepositories(basePackages = "at.spengergasse.sj2526pos1javaseed.persistance.repositories")
@EnableMongoRepositories(basePackages = "at.spengergasse.sj2526pos1javaseed.persistance.mongo")
public class Sj2526Pos1JavaSeedApplication {

    public static void main(String[] args) {
        SpringApplication.run(Sj2526Pos1JavaSeedApplication.class, args);
    }
}
