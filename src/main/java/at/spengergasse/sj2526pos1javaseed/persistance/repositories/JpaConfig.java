package at.spengergasse.sj2526pos1javaseed.persistance.repositories;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * JPA and MongoDB are both on the classpath: Spring Data needs to be told which repositories
 * belong to which store. JPA repositories live in this package, Mongo ones in persistance.mongo.
 */
@Configuration
@EnableJpaRepositories(basePackageClasses = JpaConfig.class)
public class JpaConfig {}
