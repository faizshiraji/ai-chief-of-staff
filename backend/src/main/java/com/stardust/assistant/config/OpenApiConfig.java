package com.stardust.assistant.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI openAPI() {
        final String basicAuth = "basicAuth";

        return new OpenAPI()
            .info(new Info()
                .title("AI Chief of Staff API")
                .description("""
                    Personal AI assistant for Stardust Telecom.

                    **Connectors:** Microsoft Exchange email, WhatsApp webhooks
                    **Storage:** `email_messages` and `whatsapp_messages` tables (MySQL)
                    **Messages API:** `/api/messages/email`, `/api/messages/whatsapp`, `/api/messages/stats`, `/api/messages/analytics`
                    **AI:** Claude (Haiku / Sonnet) with contact-priority routing
                    **Real-time:** WebSocket STOMP at `/ws` → topic `/topic/new-analysis`

                    Click **Authorize** and enter your app credentials (HTTP Basic).
                    """)
                .version("1.0.0")
                .contact(new Contact().name("Stardust Telecom").email("faiz.shiraji@cg-bd.com")))
            .addSecurityItem(new SecurityRequirement().addList(basicAuth))
            .components(new Components()
                .addSecuritySchemes(basicAuth, new SecurityScheme()
                    .type(SecurityScheme.Type.HTTP)
                    .scheme("basic")
                    .description("App login — default: admin / changeme")));
    }
}
