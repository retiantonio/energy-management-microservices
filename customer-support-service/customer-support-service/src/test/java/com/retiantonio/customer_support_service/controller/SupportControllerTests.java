package com.retiantonio.customer_support_service.controller;

import com.retiantonio.customer_support_service.component.ChatEventPublisher;
import com.retiantonio.customer_support_service.component.SupportRules;
import com.retiantonio.customer_support_service.configuration.SecurityConfig;
import com.retiantonio.customer_support_service.exception.GlobalExceptionHandler;
import com.retiantonio.customer_support_service.repository.ConversationRepository;
import com.retiantonio.customer_support_service.service.SupportService;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringJUnitWebConfig(SupportControllerTests.WebConfig.class)
@TestPropertySource(properties = "internal.api-key=test-internal-key")
class SupportControllerTests {

    private final String clientId = UUID.randomUUID().toString();
    private final String adminId = UUID.randomUUID().toString();

    @Autowired
    private WebApplicationContext context;

    @MockitoBean
    private ChatEventPublisher publisher;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", Filter.class))
                .build();
    }

    @Test
    void clientGetsTheRuleAnswer() throws Exception {
        mvc.perform(post("/support/messages").header("X-User-Id", clientId).header("X-User-Role", "CLIENT")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"hello\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].senderRole").value("BOT"));
    }

    @Test
    void emptyMessageIsRejected() throws Exception {
        mvc.perform(post("/support/messages").header("X-User-Id", clientId).header("X-User-Role", "CLIENT")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Message text is required."));
    }

    @Test
    void onlyAdminsSeeAllConversations() throws Exception {
        mvc.perform(get("/support/conversations").header("X-User-Id", clientId).header("X-User-Role", "CLIENT"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/support/conversations").header("X-User-Id", adminId).header("X-User-Role", "ADMIN"))
                .andExpect(status().isOk());
    }

    @Test
    void requestsWithoutGatewayHeadersAreRejected() throws Exception {
        mvc.perform(get("/support/messages")).andExpect(status().isUnauthorized());
    }

    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    @Import({SecurityConfig.class, SupportController.class, SupportService.class, SupportRules.class,
            ConversationRepository.class, GlobalExceptionHandler.class})
    static class WebConfig {
    }
}
