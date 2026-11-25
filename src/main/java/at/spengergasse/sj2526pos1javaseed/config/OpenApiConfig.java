package at.spengergasse.sj2526pos1javaseed.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Contact;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
        info =
                @Info(
                        title = "sj2526-pos1-java-seed API",
                        version = "v1",
                        description = "REST API for a browser-extension content-blocking manager. "
                                + "Provides HATEOAS-compliant endpoints for managing users, "
                                + "profiles and URL-matching rules.",
                        contact = @Contact(name = "sj2526-pos1-java-seed")),
        servers = {
            @Server(url = "http://localhost:8080", description = "Local development server"),
        })
public class OpenApiConfig {}
