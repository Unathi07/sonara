package com.sonara;

import com.sonara.support.PostgresIntegrationTest;
import org.junit.jupiter.api.Test;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.hamcrest.Matchers.containsString;

class FrontendShellTests extends PostgresIntegrationTest {
    @Test
    void publicAssetsLoadButLibraryDataStillRequiresAuthentication() throws Exception {
        var browser = webAppContextSetup(webContext).apply(springSecurity()).build();
        browser.perform(get("/index.html")).andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"auth-form\"")));
        browser.perform(get("/styles.css")).andExpect(status().isOk());
        browser.perform(get("/app.js")).andExpect(status().isOk());
        browser.perform(get("/api/songs")).andExpect(status().isUnauthorized());
        browser.perform(get("/api/playlists")).andExpect(status().isUnauthorized());
    }
}
