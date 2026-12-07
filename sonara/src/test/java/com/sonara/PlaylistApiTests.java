package com.sonara;

import com.sonara.models.*;
import com.sonara.support.PostgresIntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Real committed HTTP transactions against the suite's disposable PostgreSQL database. */
class PlaylistApiTests extends PostgresIntegrationTest {
    @Autowired JsonMapper json;
    @Autowired SongRepository songs;
    @Autowired PlaylistRepository playlists;
    @Autowired PlaylistSongRepository memberships;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    @AfterEach
    void clearOnlyTheTestDatabase() {
        memberships.deleteAllInBatch();
        playlists.deleteAllInBatch();
        songs.deleteAllInBatch();
    }

    @Test
    void createsReadsReplacesAndDeletesPlaylistDetails() throws Exception {
        String body = """
                {"name":"  Winter demos  ","context":"  A fictional season  ",
                 "startsOn":"2026-06-01","endsOn":"2026-08-31","coverPreset":"LAVENDER_DUSK"}
                """;
        var created = mvc.perform(post("/api/playlists").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.name").value("Winter demos"))
                .andExpect(jsonPath("$.context").value("A fictional season"))
                .andExpect(jsonPath("$.startsOn").value("2026-06-01"))
                .andExpect(jsonPath("$.endsOn").value("2026-08-31"))
                .andExpect(jsonPath("$.coverPreset").value("LAVENDER_DUSK"))
                .andExpect(jsonPath("$.coverUrl").value("/covers/lavender-dusk.svg"))
                .andExpect(jsonPath("$.songs").isEmpty()).andReturn();
        long id = json.readTree(created.getResponse().getContentAsString()).get("id").longValue();
        assertThat(created.getResponse().getHeader("Location")).isEqualTo("/api/playlists/" + id);
        assertThat(jdbc.queryForObject("select name from playlist where id = ?", String.class, id))
                .isEqualTo("Winter demos");
        mvc.perform(get("/api/playlists/{id}", id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Winter demos"));
        mvc.perform(put("/api/playlists/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Revised demo\",\"context\":\"   \"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.context").isEmpty()).andExpect(jsonPath("$.startsOn").isEmpty())
                .andExpect(jsonPath("$.endsOn").isEmpty())
                .andExpect(jsonPath("$.coverPreset").value("WARM_WAVES"));
        assertThat(jdbc.queryForObject("select name from playlist where id = ?", String.class, id))
                .isEqualTo("Revised demo");
        mvc.perform(delete("/api/playlists/{id}", id)).andExpect(status().isNoContent());
        mvc.perform(get("/api/playlists/{id}", id)).andExpect(status().isNotFound());
        assertThat(playlists.count()).isZero();
    }

    @Test
    void listsEmptyThenPagesSummariesInIdOrder() throws Exception {
        mvc.perform(get("/api/playlists")).andExpect(status().isOk()).andExpect(content().json("[]"))
                .andExpect(header().string("X-Total-Count", "0"));
        long first = create("Same demo");
        long second = create("Same demo");
        create("Third demo");
        mvc.perform(get("/api/playlists").param("size", "2"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(first))
                .andExpect(jsonPath("$[1].id").value(second))
                .andExpect(jsonPath("$[0].songs").doesNotExist())
                .andExpect(header().string("X-Total-Count", "3"))
                .andExpect(header().string("X-Total-Pages", "2"))
                .andExpect(header().string("X-Page", "0"))
                .andExpect(header().string("X-Page-Size", "2"));
        mvc.perform(get("/api/playlists").param("size", "2").param("page", "1"))
                .andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/playlists").param("page", "10"))
                .andExpect(content().json("[]")).andExpect(header().string("X-Page-Size", "20"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"name\":null}", "{\"name\":\"  \"}", "{\"name\":123}",
            "{\"name\":\"Demo\",\"id\":5}", "{\"name\":\"Demo\",\"typo\":true}",
            "{\"name\":\"Demo\",\"coverPreset\":\"unknown\"}",
            "{\"name\":\"Demo\",\"startsOn\":\"not-a-date\"}",
            "{\"name\":\"Demo\",\"startsOn\":\"2026-02-30\"}",
            "{\"name\":\"Demo\",\"startsOn\":\"2026-12-02\",\"endsOn\":\"2026-12-01\"}"})
    void invalidCreatesAndReplacementsLeaveCommittedDataUnchanged(String body) throws Exception {
        long id = create("Keep demo");
        for (String method : List.of("create", "replace")) {
            var request = method.equals("create") ? post("/api/playlists") : put("/api/playlists/{id}", id);
            mvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.trace").doesNotExist());
        }
        assertThat(playlists.count()).isEqualTo(1);
        assertThat(playlists.findById(id).orElseThrow().getName()).isEqualTo("Keep demo");
    }

    @Test
    void enforcesTextLengthsAndAllowsEqualOrOpenDates() throws Exception {
        for (var entry : Map.of("name", "x".repeat(121), "context", "x".repeat(501)).entrySet()) {
            String body = json.writeValueAsString(entry.getKey().equals("name")
                    ? Map.of("name", entry.getValue()) : Map.of("name", "Demo", "context", entry.getValue()));
            mvc.perform(post("/api/playlists").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors." + entry.getKey()).isNotEmpty());
        }
        for (String period : List.of("\"startsOn\":\"2026-01-01\"", "\"endsOn\":\"2026-01-01\"",
                "\"startsOn\":\"2026-01-01\",\"endsOn\":\"2026-01-01\"")) {
            mvc.perform(post("/api/playlists").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"Demo\"," + period + "}"))
                    .andExpect(status().isCreated());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"page=-1", "page=1000001", "page=2147483648", "page=no", "page=1.5",
            "size=0", "size=101", "size=no"})
    void rejectsInvalidListPagination(String parameter) throws Exception {
        String[] parts = parameter.split("=");
        mvc.perform(get("/api/playlists").param(parts[0], parts[1]))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors." + parts[0]).isNotEmpty());
    }

    @Test
    void appendsReordersRemovesAndPreservesSongsAcrossPlaylistDeletion() throws Exception {
        long playlist = create("Order demo");
        long otherPlaylist = create("Other demo");
        long first = song("First demo");
        long second = song("Second demo");
        long third = song("Third demo");
        add(playlist, first);
        add(playlist, second);
        add(playlist, third);
        add(otherPlaylist, first);
        List<Long> originalMembershipIds = jdbc.queryForList(
                "select id from playlist_song where playlist_id = ? order by id", Long.class, playlist);
        mvc.perform(put("/api/playlists/{id}/songs/order", playlist).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("songIds", List.of(third, first, second)))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.songs[0].song.id").value(third))
                .andExpect(jsonPath("$.songs[1].song.id").value(first))
                .andExpect(jsonPath("$.songs[2].position").value(2));
        assertThat(jdbc.queryForList("select song_id from playlist_song where playlist_id = ? order by position",
                Long.class, playlist)).containsExactly(third, first, second);
        assertThat(jdbc.queryForList("select id from playlist_song where playlist_id = ? order by id", Long.class, playlist))
                .isEqualTo(originalMembershipIds);
        mvc.perform(delete("/api/playlists/{id}/songs/{songId}", playlist, first)).andExpect(status().isNoContent());
        assertThat(jdbc.queryForList("select position from playlist_song where playlist_id = ? order by position",
                Integer.class, playlist)).containsExactly(0, 1);
        // A full details replacement must keep the remaining membership and ordering.
        mvc.perform(put("/api/playlists/{id}", playlist).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Revised order demo\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.songs[0].song.id").value(third));
        mvc.perform(delete("/api/playlists/{id}", playlist)).andExpect(status().isNoContent());
        assertThat(songs.count()).isEqualTo(3);
        mvc.perform(get("/api/playlists/{id}", otherPlaylist)).andExpect(status().isOk())
                .andExpect(jsonPath("$.songs[0].song.id").value(first));
    }

    @Test
    void rejectsDuplicatesAndProtectsReferencedSongsUntilMembershipIsRemoved() throws Exception {
        long playlist = create("Duplicate demo");
        long song = song("Keep demo");
        add(playlist, song);
        mvc.perform(post("/api/playlists/{id}/songs", playlist).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"songId\":" + song + "}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.errors.songId").isNotEmpty());
        mvc.perform(delete("/api/songs/{id}", song)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409)).andExpect(jsonPath("$.trace").doesNotExist());
        assertThat(songs.existsById(song)).isTrue();
        assertThat(memberships.count()).isEqualTo(1);
        mvc.perform(delete("/api/playlists/{id}/songs/{songId}", playlist, song)).andExpect(status().isNoContent());
        mvc.perform(delete("/api/songs/{id}", song)).andExpect(status().isNoContent());
    }

    @Test
    void invalidOrdersNeverPartiallyChangeMemberships() throws Exception {
        long playlist = create("Order demo");
        long first = song("First demo");
        long second = song("Second demo");
        long outsider = song("Outsider demo");
        add(playlist, first);
        add(playlist, second);
        for (List<Long> order : List.of(List.<Long>of(), List.of(first), List.of(first, first),
                List.of(second, outsider), List.of(first, second, outsider))) {
            mvc.perform(put("/api/playlists/{id}/songs/order", playlist).contentType(MediaType.APPLICATION_JSON)
                            .content(json.writeValueAsString(Map.of("songIds", order))))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.songIds").isNotEmpty());
            assertThat(jdbc.queryForList("select song_id from playlist_song where playlist_id = ? order by position",
                    Long.class, playlist)).containsExactly(first, second);
        }
        long empty = create("Empty demo");
        mvc.perform(put("/api/playlists/{id}/songs/order", empty).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"songIds\":[]}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.songs").isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"songId\":null}", "{\"songId\":0}", "{\"songId\":-1}",
            "{\"songId\":1.5}", "{\"songId\":\"1\"}", "{\"songId\":true}", "{\"songId\":1,\"id\":2}"})
    void rejectsInvalidMembershipRequests(String body) throws Exception {
        long playlist = create("Validation demo");
        mvc.perform(post("/api/playlists/{id}/songs", playlist).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        assertThat(memberships.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"songIds\":null}", "{\"songIds\":[null]}", "{\"songIds\":[-1]}",
            "{\"songIds\":[1.5]}", "{\"songIds\":[\"1\"]}", "{\"songIds\":[true]}"})
    void rejectsMalformedOrderRequests(String body) throws Exception {
        long playlist = create("Validation demo");
        mvc.perform(put("/api/playlists/{id}/songs/order", playlist).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        assertThat(memberships.count()).isZero();
    }

    @Test
    void missingPlaylistsSongsAndMembershipsUseSafeErrors() throws Exception {
        long playlist = create("Keep demo");
        long song = song("Keep demo");
        mvc.perform(get("/api/playlists/{id}", Long.MAX_VALUE)).andExpect(status().isNotFound());
        mvc.perform(put("/api/playlists/{id}", Long.MAX_VALUE).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Absent demo\"}")).andExpect(status().isNotFound());
        mvc.perform(delete("/api/playlists/{id}", Long.MAX_VALUE)).andExpect(status().isNotFound());
        mvc.perform(post("/api/playlists/{id}/songs", Long.MAX_VALUE).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"songId\":" + song + "}")).andExpect(status().isNotFound());
        mvc.perform(post("/api/playlists/{id}/songs", playlist).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"songId\":" + Long.MAX_VALUE + "}")).andExpect(status().isNotFound());
        mvc.perform(delete("/api/playlists/{id}/songs/{songId}", playlist, song)).andExpect(status().isNotFound());
        mvc.perform(put("/api/playlists/{id}/songs/order", Long.MAX_VALUE).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"songIds\":[]}")).andExpect(status().isNotFound());
        mvc.perform(get("/api/playlists/no")).andExpect(status().isBadRequest());
        assertThat(playlists.count()).isEqualTo(1);
        assertThat(songs.count()).isEqualTo(1);
        assertThat(memberships.count()).isZero();
    }

    @Test
    void enforcesMembershipLimitAndOversizedOrderLimit() throws Exception {
        long playlist = create("Full demo");
        // Seed only this isolated test database, without 500 unnecessary HTTP round trips.
        jdbc.update("insert into song (title, artist, duration_seconds, owner_id) select 'Demo ' || n, 'Demo Artist', 180, ? from generate_series(1, 500) n", testOwnerId);
        jdbc.update("insert into playlist_song (playlist_id, song_id, position, owner_id) select ?, id, (row_number() over (order by id) - 1)::integer, ? from song", playlist, testOwnerId);
        long extra = song("Extra demo");
        mvc.perform(post("/api/playlists/{id}/songs", playlist).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"songId\":" + extra + "}"))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/playlists/{id}/songs/order", playlist).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("songIds", java.util.Collections.nCopies(501, extra)))))
                .andExpect(status().isBadRequest());
        assertThat(memberships.count()).isEqualTo(500);
    }

    @Test
    void concurrentAppendsAndDuplicatesKeepAValidCommittedOrder() throws Exception {
        long playlist = create("Concurrent demo");
        long first = song("First demo");
        long second = song("Second demo");
        assertThat(concurrentAdds(playlist, first, second)).containsExactlyInAnyOrder(201, 201);
        assertThat(jdbc.queryForList("select position from playlist_song where playlist_id = ? order by position",
                Integer.class, playlist)).containsExactly(0, 1);
        mvc.perform(get("/api/playlists/{id}", playlist)).andExpect(status().isOk())
                .andExpect(jsonPath("$.songs[*].song.id", containsInAnyOrder((int) first, (int) second)));
        long duplicatePlaylist = create("Concurrent duplicate demo");
        assertThat(concurrentAdds(duplicatePlaylist, first, first)).containsExactlyInAnyOrder(201, 409);
        assertThat(jdbc.queryForObject("select count(*) from playlist_song where playlist_id = ?", Long.class,
                duplicatePlaylist)).isEqualTo(1);
    }

    @Test
    void allCoverPresetsResolveToBundledOriginalArtwork() throws Exception {
        for (CoverPreset preset : CoverPreset.values()) {
            mvc.perform(post("/api/playlists").contentType(MediaType.APPLICATION_JSON)
                            .content(json.writeValueAsString(Map.of("name", "Cover demo", "coverPreset", preset.name()))))
                    .andExpect(status().isCreated()).andExpect(jsonPath("$.coverUrl").value(preset.getCoverUrl()));
            mvc.perform(get(preset.getCoverUrl())).andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith("image/svg+xml"))
                    .andExpect(content().string(org.hamcrest.Matchers.containsString("<svg")));
        }
    }

    private List<Integer> concurrentAdds(long playlist, long first, long second) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var a = executor.submit(() -> { start.await(); return addStatus(playlist, first); });
            var b = executor.submit(() -> { start.await(); return addStatus(playlist, second); });
            start.countDown();
            return List.of(a.get(20, TimeUnit.SECONDS), b.get(20, TimeUnit.SECONDS));
        }
    }

    private int addStatus(long playlist, long song) throws Exception {
        return mvc.perform(post("/api/playlists/{id}/songs", playlist).contentType(MediaType.APPLICATION_JSON)
                .content("{\"songId\":" + song + "}")).andReturn().getResponse().getStatus();
    }

    private void add(long playlist, long song) throws Exception {
        assertThat(addStatus(playlist, song)).isEqualTo(201);
    }

    private long song(String title) {
        return songs.saveAndFlush(owned(new Song(title, "Fictional Artist", "Demo", 180))).getId();
    }

    private long create(String name) throws Exception {
        String response = mvc.perform(post("/api/playlists").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("name", name))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return json.readTree(response).get("id").longValue();
    }
}
