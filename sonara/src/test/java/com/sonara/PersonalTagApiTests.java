package com.sonara;

import com.sonara.models.Account;
import com.sonara.models.Song;
import com.sonara.models.SongRepository;
import com.sonara.support.PostgresIntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PersonalTagApiTests extends PostgresIntegrationTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired SongRepository songs;
    @Autowired JsonMapper json;
    private Long songId;
    private long entryId;
    private Long otherOwner;

    @BeforeEach
    void fixtures() throws Exception {
        songId = songs.saveAndFlush(owned(new Song("Tag fixture", "Fictional artist", "Soul", 180))).getId();
        var entry = mvc.perform(post("/api/entries").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("songId", songId, "entryDate", "2026-12-08", "note", "Keep this private note", "rating", 4))))
                .andExpect(status().isCreated()).andReturn();
        entryId = json.readTree(entry.getResponse().getContentAsString()).get("id").longValue();
    }

    @AfterEach
    void cleanup() {
        if (songId != null) jdbc.update("DELETE FROM journal_entry WHERE song_id=? AND owner_id=?", songId, testOwnerId);
        jdbc.update("DELETE FROM personal_tag WHERE owner_id=?", testOwnerId);
        if (songId != null) songs.deleteById(songId);
        if (otherOwner != null) accounts.deleteById(otherOwner);
    }

    private long tag(String name) throws Exception {
        var result = mvc.perform(post("/api/tags").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("name", name))))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.ownerId").doesNotExist()).andReturn();
        return json.readTree(result.getResponse().getContentAsString()).get("id").longValue();
    }

    private String selection(Long... ids) throws Exception {
        return json.writeValueAsString(Map.of("tagIds", List.of(ids)));
    }

    @Test
    void createRenameListAndValidateCaseInsensitiveNames() throws Exception {
        long hope = tag("  Hopeful  ");
        long home = tag("Home");
        mvc.perform(get("/api/tags/{id}", hope)).andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Hopeful"));
        mvc.perform(post("/api/tags").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"hopeful\"}"))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/tags/{id}", home).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"HOPEFUL\"}"))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/tags/{id}", hope).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"hopeful\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(hope)).andExpect(jsonPath("$.name").value("hopeful"));
        mvc.perform(get("/api/tags").param("page", "0").param("size", "1"))
                .andExpect(status().isOk()).andExpect(header().string("X-Total-Count", "2"))
                .andExpect(header().string("X-Total-Pages", "2")).andExpect(jsonPath("$[0].name").value("Home"));
        for (String body : List.of("{\"name\":\" \"}", "{\"name\":123}", "{\"name\":\"Okay\",\"ownerId\":1}",
                json.writeValueAsString(Map.of("name", "x".repeat(61))))) {
            mvc.perform(post("/api/tags").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void replaceMultipleTagsAtomicallyAndPreserveNotesWhenRenamingOrDeleting() throws Exception {
        long home = tag("Home"), hope = tag("Hopeful");
        mvc.perform(put("/api/entries/{id}/tags", entryId).contentType(MediaType.APPLICATION_JSON).content(selection(home, hope)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
        mvc.perform(put("/api/entries/{id}/tags", entryId).contentType(MediaType.APPLICATION_JSON).content(selection(home, home)))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/entries/{id}/tags", entryId).contentType(MediaType.APPLICATION_JSON).content(selection(home, Long.MAX_VALUE)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/entries/{id}/tags", entryId)).andExpect(jsonPath("$.length()").value(2));
        mvc.perform(put("/api/tags/{id}", home).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"At home\"}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/entries/{id}/tags", entryId)).andExpect(jsonPath("$[0].name").value("At home"));
        mvc.perform(delete("/api/tags/{id}", home)).andExpect(status().isNoContent());
        mvc.perform(get("/api/entries/{id}/tags", entryId)).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/entries/{id}", entryId)).andExpect(jsonPath("$.note").value("Keep this private note"))
                .andExpect(jsonPath("$.rating").value(4));
        mvc.perform(put("/api/entries/{id}/tags", entryId).contentType(MediaType.APPLICATION_JSON).content(selection()))
                .andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(get("/api/tags/{id}", hope)).andExpect(status().isOk());
    }

    @Test
    void tagsArePrivateAndDatabaseRejectsCrossOwnerMembership() throws Exception {
        long mine = tag("Home");
        otherOwner = accounts.saveAndFlush(new Account("tag-other-" + UUID.randomUUID() + "@sonara.test", "fixture")).getId();
        var other = user(otherOwner.toString());
        mvc.perform(get("/api/tags").with(other)).andExpect(content().json("[]"));
        mvc.perform(get("/api/tags/{id}", mine).with(other)).andExpect(status().isNotFound());
        mvc.perform(put("/api/tags/{id}", mine).with(other).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Forged\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/tags/{id}", mine).with(other)).andExpect(status().isNotFound());
        mvc.perform(get("/api/entries/{id}/tags", entryId).with(other)).andExpect(status().isNotFound());
        mvc.perform(put("/api/entries/{id}/tags", entryId).with(other).contentType(MediaType.APPLICATION_JSON).content(selection(mine)))
                .andExpect(status().isNotFound());
        var result = mvc.perform(post("/api/tags").with(other).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Home\"}"))
                .andExpect(status().isCreated()).andReturn();
        long foreign = json.readTree(result.getResponse().getContentAsString()).get("id").longValue();
        mvc.perform(put("/api/entries/{id}/tags", entryId).contentType(MediaType.APPLICATION_JSON).content(selection(foreign)))
                .andExpect(status().isNotFound());
        assertThatThrownBy(() -> jdbc.update("INSERT INTO journal_entry_tag(entry_id,tag_id,owner_id) VALUES (?,?,?)", entryId, foreign, testOwnerId))
                .isInstanceOf(DataIntegrityViolationException.class);
        mvc.perform(get("/api/entries/{id}/tags", entryId)).andExpect(content().json("[]"));
    }

    @Test
    void saveTagsWithReflectionAndCombineTextDateAndMultipleTagFilters() throws Exception {
        long home = tag("Home"), hope = tag("Hopeful");
        var payload = Map.of("songId", songId, "entryDate", "2026-12-09", "note", "A different memory",
                "rating", 5, "tagIds", List.of(home, hope));
        var saved = mvc.perform(post("/api/entries").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(payload)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.tags.length()").value(2)).andReturn();
        long newest = json.readTree(saved.getResponse().getContentAsString()).get("id").longValue();
        mvc.perform(put("/api/entries/{id}/tags", entryId).contentType(MediaType.APPLICATION_JSON).content(selection(home)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/entries").param("songId", songId.toString()).param("tagId", String.valueOf(home)))
                .andExpect(header().string("X-Total-Count", "2")).andExpect(jsonPath("$[0].id").value(newest));
        mvc.perform(get("/api/entries").param("tagId", String.valueOf(home), String.valueOf(hope))
                .param("q", "DIFFERENT").param("from", "2026-12-09").param("until", "2026-12-09").param("size", "1"))
                .andExpect(status().isOk()).andExpect(header().string("X-Total-Count", "1")).andExpect(jsonPath("$[0].id").value(newest))
                .andExpect(jsonPath("$[0].tags.length()").value(2));
        mvc.perform(get("/api/entries").param("songId", songId.toString()).param("q", "hopeful")).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(newest));
        mvc.perform(get("/api/entries").param("songId", songId.toString()).param("q", "%")).andExpect(content().json("[]"));
        mvc.perform(get("/api/entries").param("from", "2026-12-10").param("until", "2026-12-08")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/entries").param("tagId", String.valueOf(Long.MAX_VALUE))).andExpect(status().isNotFound());
        mvc.perform(put("/api/entries/{id}", newest).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("songId", songId, "entryDate", "2026-12-09", "note", "Should roll back",
                        "tagIds", List.of(Long.MAX_VALUE)))))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/entries/{id}", newest)).andExpect(jsonPath("$.note").value("A different memory"))
                .andExpect(jsonPath("$.tags.length()").value(2));
        mvc.perform(put("/api/entries/{id}", newest).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("songId", songId, "entryDate", "2026-12-09", "note", "Preserve tags"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.tags.length()").value(2));
        mvc.perform(put("/api/entries/{id}", newest).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("songId", songId, "entryDate", "2026-12-09", "tagIds", List.of()))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.tags.length()").value(0));
    }

    @Test
    void deletingEntryDoesNotDeleteItsTags() throws Exception {
        long home = tag("Home");
        mvc.perform(put("/api/entries/{id}/tags", entryId).contentType(MediaType.APPLICATION_JSON).content(selection(home)))
                .andExpect(status().isOk());
        mvc.perform(delete("/api/entries/{id}", entryId)).andExpect(status().isNoContent());
        mvc.perform(get("/api/tags/{id}", home)).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM journal_entry_tag WHERE entry_id=?", Long.class, entryId)).isZero();
        assertThat(songs.existsById(songId)).isTrue();
    }
}
