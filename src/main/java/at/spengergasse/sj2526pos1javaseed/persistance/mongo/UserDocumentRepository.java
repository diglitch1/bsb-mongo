package at.spengergasse.sj2526pos1javaseed.persistance.mongo;

import org.springframework.data.mongodb.repository.MongoRepository;

public interface UserDocumentRepository extends MongoRepository<UserDocument, Long> {}
