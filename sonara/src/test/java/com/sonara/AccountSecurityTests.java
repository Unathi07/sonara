package com.sonara;

import com.sonara.models.*;
import com.sonara.requests.RegistrationRequest;
import com.sonara.support.PostgresIntegrationTest;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.json.JsonMapper;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup;

/** Real authentication sessions and filters, without a default authenticated principal. */
class AccountSecurityTests extends PostgresIntegrationTest {
    private static final String PASSWORD = "fictional-test-password-123";
    @Autowired JsonMapper json;
    @Autowired PasswordEncoder passwords;
    @Autowired SongRepository songs;
    @Autowired PlaylistRepository playlists;
    @Autowired PlaylistSongRepository memberships;
    @Autowired JdbcTemplate jdbc;
    @Autowired JournalEntryRepository entries;

    @BeforeEach
    void anonymousClient() {
        mvc = webAppContextSetup(webContext).apply(springSecurity()).build();
        clearData();
    }
    @AfterEach
    void clearData() {
        entries.deleteAllInBatch();
        memberships.deleteAllInBatch();
        playlists.deleteAllInBatch();
        songs.deleteAllInBatch();
        accounts.findAll().stream().filter(a -> !a.getEmail().equals("fixture@sonara.test")).forEach(accounts::delete);
    }
    @Test
    void anonymousRequestsAndMissingOrInvalidCsrfTokensAreRejected() throws Exception {
        for (String path : List.of("/api/songs", "/api/playlists", "/api/entries", "/api/auth/me"))
            mvc.perform(get(path)).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.status").value(401))
                    .andExpect(jsonPath("$.trace").doesNotExist());
        mvc.perform(post("/api/songs").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(songBody()))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(registration("demo@sonara.test")))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.status").value(403));
        mvc.perform(post("/api/auth/login").with(csrf().useInvalidToken()).param("email", "demo@sonara.test").param("password", PASSWORD))
                .andExpect(status().isForbidden());
        mvc.perform(get("/covers/warm-waves.svg")).andExpect(status().isOk());
    }
    @Test
    void realCsrfRoundTripRotatesSessionAndLogoutInvalidatesIt() throws Exception {
        MvcResult result = mvc.perform(get("/api/auth/csrf")).andExpect(status().isOk()).andReturn();
        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        String oldId = session.getId();
        var token = json.readTree(result.getResponse().getContentAsString());
        String header = token.get("headerName").asString();
        String value = token.get("token").asString();
        mvc.perform(post("/api/auth/register").session(session).header(header, value).contentType(MediaType.APPLICATION_JSON)
                        .content(registration("demo@sonara.test")))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
        mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").session(session).header(header, value)
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED).param("email", "DEMO@SONARA.TEST").param("password", PASSWORD))
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value("demo@sonara.test"))
                .andExpect(content().string(not(containsString("password"))));
        assertThat(session.getId()).isNotEqualTo(oldId);
        var fresh = mvc.perform(get("/api/auth/csrf").session(session)).andReturn();
        String nextToken = json.readTree(fresh.getResponse().getContentAsString()).get("token").asString();
        mvc.perform(post("/api/songs").session(session).header(header, nextToken).contentType(MediaType.APPLICATION_JSON).content(songBody()))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.ownerId").doesNotExist());
        mvc.perform(post("/api/auth/logout").session(session)).andExpect(status().isForbidden());
        mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isOk());
        String authenticatedId = session.getId();
        mvc.perform(post("/api/auth/logout").session(session).header(header, nextToken)).andExpect(status().isNoContent());
        assertThat(session.isInvalid()).isTrue();
        mvc.perform(get("/api/songs").cookie(new Cookie("JSESSIONID", authenticatedId))).andExpect(status().isUnauthorized());
    }
    @Test
    void passwordsAreSaltedHashedAndDuplicateAccountsHaveSafeErrors() throws Exception {
        register("demo@sonara.test");
        Account account = accounts.findByEmail("demo@sonara.test").orElseThrow();
        assertThat(account.getPasswordHash()).startsWith("$2a$12$").isNotEqualTo(PASSWORD);
        assertThat(passwords.matches(PASSWORD, account.getPasswordHash())).isTrue();
        register("other@sonara.test");
        assertThat(accounts.findByEmail("other@sonara.test").orElseThrow().getPasswordHash()).isNotEqualTo(account.getPasswordHash());
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(registration("DEMO@SONARA.TEST")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("Unable to register with those details"))
                .andExpect(content().string(not(containsString("password_hash"))));
        assertThat(new RegistrationRequest("demo@sonara.test", PASSWORD).toString()).doesNotContain(PASSWORD);
    }
    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"email\":\"bad\",\"password\":\"fictional-password\"}",
            "{\"email\":\"demo@sonara.test\",\"password\":\"short\"}",
            "{\"email\":123,\"password\":\"fictional-password\"}",
            "{\"email\":\"demo@sonara.test\",\"password\":123}",
            "{\"email\":\"demo@sonara.test\",\"password\":\"fictional-password\",\"id\":1}",
            "{\"email\":\"demo@sonara.test\",\"password\":\"fictional-password\",\"ownerId\":1}"})
    void invalidRegistrationsCannotCreateAnAccount(String body) throws Exception {
        long before = accounts.count();
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        assertThat(accounts.count()).isEqualTo(before);
    }
    @Test
    void longMultibytePasswordsAndInvalidCredentialsNeverBecomeServerErrors() throws Exception {
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", "demo@sonara.test", "password", "\u754c".repeat(30)))))
                .andExpect(status().isBadRequest());
        register("demo@sonara.test");
        for (String password : List.of("wrong-password", "x".repeat(1000), "\u754c".repeat(30)))
            mvc.perform(post("/api/auth/login").with(csrf()).param("email", "demo@sonara.test").param("password", password))
                    .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.message").value("Invalid email or password"));
        mvc.perform(post("/api/auth/login").with(csrf()).param("email", "absent@sonara.test").param("password", PASSWORD))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.message").value("Invalid email or password"));
    }
    @Test
    void twoUsersCannotReadWriteDeleteOrIndirectlyReferenceEachOthersLibrary() throws Exception {
        register("alice@sonara.test"); register("bob@sonara.test");
        var alice = login("alice@sonara.test"); var bob = login("bob@sonara.test");
        long aSong = createSong(alice), bSong = createSong(bob);
        long aPlaylist = createPlaylist(alice), bPlaylist = createPlaylist(bob);
        mvc.perform(post("/api/playlists/{id}/songs", aPlaylist).session(alice).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"songId\":" + aSong + "}")).andExpect(status().isCreated());
        mvc.perform(get("/api/songs").session(bob).param("q", "Fixture").param("ownerId", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(bSong)).andExpect(header().string("X-Total-Count", "1"));
        mvc.perform(get("/api/playlists").session(bob)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].id").value(bPlaylist));
        mvc.perform(get("/api/songs/{id}", aSong).session(bob)).andExpect(status().isNotFound());
        mvc.perform(put("/api/songs/{id}", aSong).session(bob).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(songBody()))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/songs/{id}", aSong).session(bob).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(get("/api/playlists/{id}", aPlaylist).session(bob)).andExpect(status().isNotFound());
        mvc.perform(put("/api/playlists/{id}", aPlaylist).session(bob).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Change\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/playlists/{id}", aPlaylist).session(bob).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(post("/api/playlists/{id}/songs", aPlaylist).session(bob).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"songId\":" + bSong + "}")).andExpect(status().isNotFound());
        mvc.perform(post("/api/playlists/{id}/songs", bPlaylist).session(bob).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"songId\":" + aSong + "}")).andExpect(status().isNotFound());
        mvc.perform(delete("/api/playlists/{id}/songs/{songId}", aPlaylist, aSong).session(bob).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(put("/api/playlists/{id}/songs/order", aPlaylist).session(bob).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"songIds\":[]}")).andExpect(status().isNotFound());
        for (String field : List.of("ownerId", "userId")) {
            mvc.perform(post("/api/songs").session(bob).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                    .content(songBody().replace("}", ",\"" + field + "\":1}"))).andExpect(status().isBadRequest());
            mvc.perform(post("/api/playlists").session(bob).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"name\":\"Demo\",\"" + field + "\":1}")).andExpect(status().isBadRequest());
        }
        long bobId = accounts.findByEmail("bob@sonara.test").orElseThrow().getId();
        assertThatThrownBy(() -> jdbc.update("insert into playlist_song(playlist_id,song_id,position,owner_id) values (?,?,1,?)", aPlaylist,bSong,bobId))
                .isInstanceOf(DataIntegrityViolationException.class);
        mvc.perform(get("/api/playlists/{id}", aPlaylist).session(alice)).andExpect(status().isOk())
                .andExpect(jsonPath("$.songs[0].song.id").value(aSong));
        assertThat(songs.count()).isEqualTo(2);
    }
    @Test
    void registrationNeverClaimsUnassignedLegacyRecords() throws Exception {
        Song legacy = songs.saveAndFlush(new Song("Legacy fixture","Demo",null,180));
        Playlist collection = playlists.saveAndFlush(new Playlist("Legacy collection",null,null,null,CoverPreset.WARM_WAVES));
        register("new@sonara.test"); var session = login("new@sonara.test");
        mvc.perform(get("/api/songs").session(session)).andExpect(content().json("[]"));
        mvc.perform(get("/api/playlists").session(session)).andExpect(content().json("[]"));
        mvc.perform(get("/api/songs/{id}",legacy.getId()).session(session)).andExpect(status().isNotFound());
        mvc.perform(get("/api/playlists/{id}",collection.getId()).session(session)).andExpect(status().isNotFound());
        assertThat(songs.findById(legacy.getId()).orElseThrow().getOwnerId()).isNull();
    }
    @Test
    void deletionRequiresPasswordPreservesOtherOwnersAndNeverRevivesOldSessions() throws Exception {
        register("alice@sonara.test"); register("bob@sonara.test");
        var alice = login("alice@sonara.test"); var elsewhere = login("alice@sonara.test"); var bob = login("bob@sonara.test");
        long aSong=createSong(alice), aPlaylist=createPlaylist(alice), bSong=createSong(bob), bPlaylist=createPlaylist(bob);
        mvc.perform(post("/api/entries").session(alice).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"songId\":"+aSong+",\"note\":\"Private Alice fixture\"}")).andExpect(status().isCreated());
        mvc.perform(post("/api/entries").session(bob).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"songId\":"+bSong+",\"note\":\"Private Bob fixture\"}")).andExpect(status().isCreated());
        var aTag = mvc.perform(post("/api/tags").session(alice).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Alice tag\"}")).andExpect(status().isCreated()).andReturn();
        var bTag = mvc.perform(post("/api/tags").session(bob).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Bob tag\"}")).andExpect(status().isCreated()).andReturn();
        long aTagId = json.readTree(aTag.getResponse().getContentAsString()).get("id").longValue();
        long bTagId = json.readTree(bTag.getResponse().getContentAsString()).get("id").longValue();
        for (long[] pair : List.of(new long[]{aSong, aTagId}, new long[]{bSong, bTagId})) {
            jdbc.update("INSERT INTO journal_entry_tag(entry_id,tag_id,owner_id) SELECT id,?,owner_id FROM journal_entry WHERE song_id=?", pair[1], pair[0]);
        }
        mvc.perform(post("/api/playlists/{id}/songs",aPlaylist).session(alice).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"songId\":"+aSong+"}")).andExpect(status().isCreated());
        Song legacy=songs.saveAndFlush(new Song("Unassigned fixture","Demo",null,180));
        mvc.perform(delete("/api/auth/me").session(alice).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized());
        assertThat(accounts.findByEmail("alice@sonara.test")).isPresent();
        mvc.perform(delete("/api/auth/me").session(alice).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("password",PASSWORD)))).andExpect(status().isNoContent());
        assertThat(alice.isInvalid()).isTrue();
        mvc.perform(get("/api/songs").session(elsewhere)).andExpect(status().isUnauthorized());
        assertThat(accounts.findByEmail("alice@sonara.test")).isEmpty();
        assertThat(jdbc.queryForObject("select count(*) from journal_entry", Integer.class)).isEqualTo(1);
        mvc.perform(get("/api/entries").session(bob)).andExpect(jsonPath("$[0].note").value("Private Bob fixture"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM personal_tag WHERE id=?", Integer.class, aTagId)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM journal_entry_tag WHERE tag_id=?", Integer.class, aTagId)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM journal_entry_tag WHERE tag_id=?", Integer.class, bTagId)).isEqualTo(1);
        mvc.perform(get("/api/tags/{id}", bTagId).session(bob)).andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Bob tag"));
        assertThat(songs.existsById(aSong)).isFalse(); assertThat(playlists.existsById(aPlaylist)).isFalse();
        assertThat(songs.existsById(legacy.getId())).isTrue();
        register("alice@sonara.test"); createSong(login("alice@sonara.test"));
        mvc.perform(get("/api/songs").session(elsewhere)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/songs/{id}",bSong).session(bob)).andExpect(status().isOk());
        mvc.perform(get("/api/playlists/{id}",bPlaylist).session(bob)).andExpect(status().isOk());
    }
    @Test
    void concurrentDuplicateRegistrationCreatesOneAccount() throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        try(var executor=Executors.newFixedThreadPool(2)) {
            Callable<Integer> task=()->{
                start.await();
                return mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(registration("duplicate@sonara.test"))).andReturn().getResponse().getStatus();
            };
            var a=executor.submit(task); var b=executor.submit(task); start.countDown();
            assertThat(List.of(a.get(20,TimeUnit.SECONDS),b.get(20,TimeUnit.SECONDS))).containsExactlyInAnyOrder(201,409);
        }
        assertThat(accounts.findByEmail("duplicate@sonara.test")).isPresent();
    }
    private String registration(String email) throws Exception {return json.writeValueAsString(Map.of("email",email,"password",PASSWORD));}
    private void register(String email) throws Exception {
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(registration(email))).andExpect(status().isCreated());
    }
    private MockHttpSession login(String email) throws Exception {
        var result=mvc.perform(post("/api/auth/login").with(csrf()).param("email",email).param("password",PASSWORD))
                .andExpect(status().isOk()).andReturn();
        return (MockHttpSession)result.getRequest().getSession(false);
    }
    private String songBody(){return "{\"title\":\"Fixture song\",\"artist\":\"Demo Artist\",\"durationSeconds\":180}";}
    private long createSong(MockHttpSession session) throws Exception {
        var result=mvc.perform(post("/api/songs").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(songBody()))
                .andExpect(status().isCreated()).andReturn();
        return json.readTree(result.getResponse().getContentAsString()).get("id").longValue();
    }
    private long createPlaylist(MockHttpSession session) throws Exception {
        var result=mvc.perform(post("/api/playlists").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Fixture collection\"}"))
                .andExpect(status().isCreated()).andReturn();
        return json.readTree(result.getResponse().getContentAsString()).get("id").longValue();
    }
}
