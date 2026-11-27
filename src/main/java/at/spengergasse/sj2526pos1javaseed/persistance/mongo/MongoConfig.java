package at.spengergasse.sj2526pos1javaseed.persistance.mongo;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.repository.config.EnableMongoRepositories;

/** Mongo repositories live in this package (see JpaConfig for why this is needed). */
@Configuration
@EnableMongoRepositories(basePackageClasses = MongoConfig.class)
public class MongoConfig {}
