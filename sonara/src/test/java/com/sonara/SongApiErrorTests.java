package com.sonara;

import com.sonara.controllers.SongController;
import com.sonara.exceptions.ApiExceptionHandler;
import com.sonara.services.SongService;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;

class SongApiErrorTests {
    @Test
    void unexpectedServiceFailureReturnsASafeServerError() throws Exception {
        SongService service = mock(SongService.class);
        when(service.searchSongs("", "", 0, 20)).thenThrow(new IllegalStateException("synthetic private storage details"));
        MockMvc mvc = standaloneSetup(new SongController(service))
                .setControllerAdvice(new ApiExceptionHandler()).build();

        mvc.perform(get("/api/songs"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.message").value("An unexpected error occurred"))
                .andExpect(jsonPath("$.errors").isEmpty())
                .andExpect(jsonPath("$.trace").doesNotExist())
                .andExpect(jsonPath("$.exception").doesNotExist())
                .andExpect(content().string(not(containsString("private storage details"))));
    }
}
