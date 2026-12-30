package com.sonara;

import com.sonara.models.*;
import com.sonara.support.PostgresIntegrationTest;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.json.JsonMapper;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class JournalEntryApiTests extends PostgresIntegrationTest {
    @Autowired JournalEntryRepository entries;
    @Autowired SongRepository songs;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    private Long songId;
    @BeforeEach void fixture() {
        entries.deleteAllInBatch();
        songId = songs.saveAndFlush(owned(new Song("Entry fixture", "Fictional Artist", "Soul", 210))).getId();
    }
    @AfterEach void cleanEntries() { entries.deleteAllInBatch(); }
    private String body(String date, Integer rating, String note) throws Exception {
        var data = new java.util.HashMap<String, Object>(); data.put("songId", songId);
        data.put("entryDate", date); data.put("rating", rating); data.put("note", note);
        return json.writeValueAsString(data);
    }
    private long create(String date, Integer rating, String note) throws Exception {
        var result = mvc.perform(post("/api/entries").contentType(MediaType.APPLICATION_JSON).content(body(date, rating, note)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.updatedAt").isNotEmpty()).andExpect(jsonPath("$.ownerId").doesNotExist()).andReturn();
        long id = json.readTree(result.getResponse().getContentAsString()).get("id").longValue();
        mvc.perform(get("/api/entries/{id}", id)).andExpect(status().isOk())
                .andExpect(content().json(result.getResponse().getContentAsString()));
        return id;
    }
    @Test void repeatedReflectionsKeepIndependentHistoryAndCanBeClearedOrDeleted() throws Exception {
        long first = create("2026-12-01", 5, "First thought\nStill mine");
        long second = create("2026-12-08", 2, "A different day");
        String created = mvc.perform(get("/api/entries/{id}", first)).andReturn().getResponse().getContentAsString();
        var before = json.readTree(created);
        mvc.perform(put("/api/entries/{id}", first).contentType(MediaType.APPLICATION_JSON).content(body("2026-12-02", null, null)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.rating").isEmpty()).andExpect(jsonPath("$.note").isEmpty())
                .andExpect(jsonPath("$.createdAt").value(before.get("createdAt").asString()));
        mvc.perform(get("/api/entries/{id}", second)).andExpect(jsonPath("$.rating").value(2)).andExpect(jsonPath("$.note").value("A different day"));
        mvc.perform(get("/api/entries").param("songId", songId.toString()).param("size", "1"))
                .andExpect(header().string("X-Total-Count", "2")).andExpect(header().string("X-Total-Pages", "2"))
                .andExpect(jsonPath("$[0].id").value(second));
        mvc.perform(delete("/api/entries/{id}", first)).andExpect(status().isNoContent());
        mvc.perform(get("/api/entries/{id}", first)).andExpect(status().isNotFound());
        assertThat(songs.existsById(songId)).isTrue();
        assertThat(entries.existsById(second)).isTrue();
    }
    @Test void defaultsDateAndAuditFieldsOnServerAndKeepsBlankDistinctFromOneStar() throws Exception {
        long id = create(null, null, "  ");
        mvc.perform(get("/api/entries/{id}", id)).andExpect(jsonPath("$.entryDate").value(LocalDate.now(ZoneOffset.UTC).toString()))
                .andExpect(jsonPath("$.rating").isEmpty()).andExpect(jsonPath("$.note").isEmpty());
        create(LocalDate.now(ZoneOffset.UTC).toString(), 1, "a".repeat(2000));
        mvc.perform(get("/api/entries")).andExpect(jsonPath("$[0].rating").value(1));
    }
    @ParameterizedTest @ValueSource(strings = {"0", "6", "1.5", "\"5\""})
    void rejectsInvalidOrCoercedRatings(String rating) throws Exception {
        mvc.perform(post("/api/entries").contentType(MediaType.APPLICATION_JSON)
                .content("{\"songId\":" + songId + ",\"rating\":" + rating + "}"))
                .andExpect(status().isBadRequest());
        assertThat(entries.count()).isZero();
    }
    @Test void rejectsOversizeNoteInvalidDateAndForgedServerFieldsWithoutChangingEntry() throws Exception {
        long id = create("2026-12-08", 4, "Preserve me");
        for (String request : new String[]{body("2026-12-08", 4, "a".repeat(2001)), body("2026-02-30", 4, "Bad date"),
                "{\"songId\":" + songId + ",\"ownerId\":1}", "{\"songId\":" + songId + ",\"createdAt\":\"2026-01-01T00:00:00Z\"}"}) {
            mvc.perform(put("/api/entries/{id}", id).contentType(MediaType.APPLICATION_JSON).content(request)).andExpect(status().isBadRequest());
        }
        mvc.perform(get("/api/entries/{id}", id)).andExpect(jsonPath("$.note").value("Preserve me"));
        mvc.perform(get("/api/entries").param("size", "101")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/entries").param("page", "-1")).andExpect(status().isBadRequest());
    }
    @Test void oneAccountCannotReadChangeDeleteOrReferenceAnotherAccountsEntriesOrSongs() throws Exception {
        long id = create("2026-12-08", 3, "Private fixture");
        var other = accounts.saveAndFlush(new Account("entry-other@sonara.test", "unused-test-hash"));
        var user = user(other.getId().toString());
        mvc.perform(get("/api/entries").with(user)).andExpect(content().json("[]"));
        mvc.perform(get("/api/entries/{id}", id).with(user)).andExpect(status().isNotFound());
        mvc.perform(put("/api/entries/{id}", id).with(user).contentType(MediaType.APPLICATION_JSON).content(body(null, 1, "Forged"))).andExpect(status().isNotFound());
        mvc.perform(delete("/api/entries/{id}", id).with(user)).andExpect(status().isNotFound());
        mvc.perform(post("/api/entries").with(user).contentType(MediaType.APPLICATION_JSON).content(body(null, 1, "Forged"))).andExpect(status().isNotFound());
        mvc.perform(get("/api/entries").with(user).param("songId", songId.toString())).andExpect(status().isNotFound());
        assertThatThrownBy(() -> jdbc.update("insert into journal_entry(owner_id,song_id,entry_date,created_at,updated_at) values (?,?,CURRENT_DATE,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)", other.getId(), songId))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    }
    @Test void referencedSongsAreProtectedAndDatabaseChecksRejectInvalidRatings() throws Exception {
        long id = create("2026-12-08", 5, "Keep this history");
        mvc.perform(delete("/api/songs/{id}", songId)).andExpect(status().isConflict());
        assertThat(entries.existsById(id)).isTrue();
        assertThatThrownBy(() -> jdbc.update("update journal_entry set rating=0 where id=?", id))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    }
}
