package com.sonara.support;

import com.sonara.models.*;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(PostgresTestConfiguration.class)
public abstract class PostgresIntegrationTest {
    @Autowired protected WebApplicationContext webContext;
    @Autowired protected AccountRepository accounts;
    protected MockMvc mvc;
    protected Long testOwnerId;
    @BeforeEach
    void authenticatedTestClient() {
        // Isolated behavior-test fixture only, not an application bootstrap account.
        var fixture = accounts.findByEmail("fixture@sonara.test").orElseGet(() ->
                accounts.saveAndFlush(new Account("fixture@sonara.test", "unused-test-hash")));
        testOwnerId = fixture.getId();
        mvc = webAppContextSetup(webContext).apply(springSecurity())
                .defaultRequest(get("/").with(user(testOwnerId.toString())).with(csrf())).build();
    }
    protected Song owned(Song song) {
        song.setOwnerId(testOwnerId);
        return song;
    }
}
