package com.sonara;

import com.sonara.models.SongRepository;
import com.sonara.support.PostgresIntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** No surrounding test transaction: requests must commit their changes to PostgreSQL. */
class SongApiTests extends PostgresIntegrationTest {
    @Autowired private MockMvc mvc;
    @Autowired private SongRepository repository;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private JsonMapper json;

    @BeforeEach
    @AfterEach
    void clearOnlyTheTestDatabase() {
        repository.deleteAllInBatch();
    }

    @Test
    void listsAnEmptyLibrary() throws Exception {
        mvc.perform(get("/api/songs"))
                .andExpect(status().isOk()).andExpect(content().json("[]"));
    }

    @Test
    void listsEverySavedSongWithoutAssumingAnOrder() throws Exception {
        long first = create("First Demo");
        long second = create("Second Demo");
        mvc.perform(get("/api/songs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[*].id", containsInAnyOrder((int) first, (int) second)))
                .andExpect(jsonPath("$[*].title", containsInAnyOrder("First Demo", "Second Demo")));
    }

    @Test
    void completesCreateReadUpdateDeleteWithCommittedDatabaseChanges() throws Exception {
        long id = create("Original Demo");
        Map<String, Object> saved = stored(id);
        assertThat(saved).containsEntry("title", "Original Demo")
                .containsEntry("artist", "Fictional Artist")
                .containsEntry("genre", "Demo").containsEntry("duration_seconds", 180);
        mvc.perform(get("/api/songs/{id}", id))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Original Demo"));

        String replacement = """
                {"title":"Revised Demo","artist":"Another Artist","genre":"Soul","durationSeconds":215}
                """;
        mvc.perform(put("/api/songs/{id}", id).contentType(MediaType.APPLICATION_JSON).content(replacement))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id));
        assertThat(stored(id)).containsEntry("title", "Revised Demo")
                .containsEntry("artist", "Another Artist")
                .containsEntry("genre", "Soul").containsEntry("duration_seconds", 215);
        mvc.perform(get("/api/songs/{id}", id))
                .andExpect(status().isOk()).andExpect(jsonPath("$.durationSeconds").value(215));

        mvc.perform(delete("/api/songs/{id}", id)).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select count(*) from song where id = ?", Long.class, id)).isZero();
        mvc.perform(get("/api/songs/{id}", id))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.status").value(404));
        mvc.perform(delete("/api/songs/{id}", id)).andExpect(status().isNotFound());
    }

    @Test
    void updatingOneSongDoesNotChangeAnother() throws Exception {
        long first = create("First Demo");
        long second = create("Second Demo");
        Map<String, Object> untouched = stored(second);
        mvc.perform(put("/api/songs/{id}", first).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Updated\",\"artist\":\"Artist\",\"durationSeconds\":190}"))
                .andExpect(status().isOk());
        assertThat(stored(first)).containsEntry("title", "Updated").containsEntry("genre", null);
        assertThat(stored(second)).isEqualTo(untouched);
        assertThat(repository.count()).isEqualTo(2);
    }

    @Test
    void failedUpdatesAndSubmittedIdsLeaveCommittedDataUnchanged() throws Exception {
        long id = create("Keep This Demo");
        Map<String, Object> before = stored(id);
        mvc.perform(put("/api/songs/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\" \",\"artist\":\"Artist\",\"durationSeconds\":0}"))
                .andExpect(status().isBadRequest());
        String suppliedId = "{\"id\":" + id + ",\"title\":\"Replacement\",\"artist\":\"Artist\",\"durationSeconds\":180}";
        mvc.perform(post("/api/songs").contentType(MediaType.APPLICATION_JSON).content(suppliedId))
                .andExpect(status().isBadRequest());
        assertThat(stored(id)).isEqualTo(before);
        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    void missingTargetOperationsDoNotChangeExistingSongs() throws Exception {
        long id = create("Keep This Demo");
        Map<String, Object> before = stored(id);
        mvc.perform(get("/api/songs/{id}", Long.MAX_VALUE)).andExpect(status().isNotFound());
        mvc.perform(put("/api/songs/{id}", Long.MAX_VALUE).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Absent\",\"artist\":\"Artist\",\"durationSeconds\":180}"))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/songs/{id}", Long.MAX_VALUE)).andExpect(status().isNotFound());
        assertThat(stored(id)).isEqualTo(before);
        assertThat(repository.count()).isEqualTo(1);
    }

    private long create(String title) throws Exception {
        String body = json.writeValueAsString(Map.of("title", title, "artist", "Fictional Artist",
                "genre", "Demo", "durationSeconds", 180));
        String response = mvc.perform(post("/api/songs").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return json.readTree(response).get("id").longValue();
    }

    private Map<String, Object> stored(long id) {
        return jdbc.queryForMap("select title, artist, genre, duration_seconds from song where id = ?", id);
    }
}
