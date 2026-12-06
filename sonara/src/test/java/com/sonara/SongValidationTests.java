package com.sonara;

import com.sonara.models.Song;
import com.sonara.models.SongRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SongValidationTests {
    private static final String VALID = """
            {"title":"Demo Song","artist":"Demo Artist","durationSeconds":180}
            """;

    @Autowired private MockMvc mvc;
    @Autowired private SongRepository repository;
    @Autowired private JsonMapper json;

    @Test
    void createsSongWithGeneratedIdAndOptionalGenre() throws Exception {
        long before = repository.count();
        String response = mvc.perform(post("/api/songs").contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("Demo Song"))
                .andReturn().getResponse().getContentAsString();
        long id = json.readTree(response).get("id").longValue();
        Song stored = repository.findById(id).orElseThrow();
        assertThat(repository.count()).isEqualTo(before + 1);
        assertThat(stored.getGenre()).isNull();
        assertThat(stored.getDurationSeconds()).isEqualTo(180);
    }

    @Test
    void replacesSongDetailsWithoutChangingItsId() throws Exception {
        Song stored = saveSong();
        mvc.perform(put("/api/songs/{id}", stored.getId()).contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(stored.getId()))
                .andExpect(jsonPath("$.title").value("Demo Song"));
        Song updated = repository.findById(stored.getId()).orElseThrow();
        assertThat(updated.getTitle()).isEqualTo("Demo Song");
        assertThat(updated.getGenre()).isNull();
    }

    @ParameterizedTest(name = "{0} rejects invalid body {index}")
    @MethodSource("invalidRequests")
    void rejectsInvalidCreateAndUpdateWithoutChangingData(String method, String body) throws Exception {
        Song stored = saveSong();
        long before = repository.count();
        String path = method.equals("POST") ? "/api/songs" : "/api/songs/" + stored.getId();
        mvc.perform(request(HttpMethod.valueOf(method), path)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").isString())
                .andExpect(jsonPath("$.errors").isMap())
                .andExpect(jsonPath("$.trace").doesNotExist())
                .andExpect(jsonPath("$.exception").doesNotExist());
        assertThat(repository.count()).isEqualTo(before);
        Song unchanged = repository.findById(stored.getId()).orElseThrow();
        assertThat(unchanged.getTitle()).isEqualTo("Original Song");
        assertThat(unchanged.getArtist()).isEqualTo("Original Artist");
        assertThat(unchanged.getGenre()).isEqualTo("Demo");
        assertThat(unchanged.getDurationSeconds()).isEqualTo(200);
    }

    static Stream<Arguments> invalidRequests() {
        String valid = VALID.strip();
        return Stream.of("POST", "PUT").flatMap(method -> Stream.of(
                "{}", "null", "[]", "{", "",
                valid.replace("Demo Song", "   "),
                valid.replace("Demo Artist", ""),
                valid.replace("\"title\":\"Demo Song\",", ""),
                valid.replace("\"artist\":\"Demo Artist\",", ""),
                valid.replace("\"durationSeconds\":180", "\"durationSeconds\":null"),
                "{\"title\":\"Demo\",\"artist\":\"Artist\"}",
                valid.replace("180", "0"), valid.replace("180", "-1"),
                valid.replace("180", "1.5"), valid.replace("180", "\"180\""),
                valid.replace("180", "2147483648"), valid.replace("180", "true"),
                valid.replace("Demo Song", "x".repeat(256)),
                valid.replace("Demo Artist", "x".repeat(256)),
                valid.replace("\"Demo Song\"", "123"),
                valid.replace("\"Demo Song\"", "true"),
                valid.replace("\"Demo Artist\"", "123"),
                valid.replace("}", ",\"genre\":false}"),
                valid.replace("}", ",\"genre\":\"" + "x".repeat(256) + "\"}"),
                valid.replace("}", ",\"id\":123456}"),
                valid.replace("}", ",\"id\":null}"),
                valid.replace("}", ",\"duratonSeconds\":180}")
        ).map(body -> Arguments.of(method, body)));
    }

    @Test
    void acceptsTextLengthBoundaryAndPositiveDurationBoundary() throws Exception {
        String text = "x".repeat(255);
        String body = "{\"title\":\"" + text + "\",\"artist\":\"" + text
                + "\",\"genre\":\"" + text + "\",\"durationSeconds\":1}";
        mvc.perform(post("/api/songs").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value(text))
                .andExpect(jsonPath("$.durationSeconds").value(1));
    }

    @Test
    void returnsActionableMessagesForEachInvalidField() throws Exception {
        mvc.perform(post("/api/songs").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\" \",\"artist\":null,\"durationSeconds\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid song details"))
                .andExpect(jsonPath("$.errors.title").value("Title must not be blank"))
                .andExpect(jsonPath("$.errors.artist").value("Artist must not be blank"))
                .andExpect(jsonPath("$.errors.durationSeconds").value("Duration must be greater than zero"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"GET", "PUT", "DELETE"})
    void returnsCommonNotFoundErrorForMissingSong(String method) throws Exception {
        MockHttpServletRequestBuilder request = request(HttpMethod.valueOf(method), "/api/songs/" + Long.MAX_VALUE);
        if (method.equals("PUT")) {
            request.contentType(MediaType.APPLICATION_JSON).content(VALID);
        }
        mvc.perform(request)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Song with ID " + Long.MAX_VALUE + " was not found"))
                .andExpect(jsonPath("$.errors").isEmpty())
                .andExpect(jsonPath("$.trace").doesNotExist());
    }

    @Test
    void deletesExistingSongAndReturnsNotFoundForRepeatDelete() throws Exception {
        long id = saveSong().getId();
        mvc.perform(delete("/api/songs/{id}", id)).andExpect(status().isNoContent()).andExpect(content().string(""));
        assertThat(repository.existsById(id)).isFalse();
        mvc.perform(delete("/api/songs/{id}", id))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.status").value(404));
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "999999999999999999999999999"})
    void returnsBadRequestForInvalidId(String id) throws Exception {
        mvc.perform(get("/api/songs/{id}", id))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.id").isString());
    }

    @Test
    void usesCommonErrorFormatAndPreservesAllowHeaderForWrongMethod() throws Exception {
        mvc.perform(patch("/api/songs"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().exists("Allow"))
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.message").value("Method Not Allowed"));
    }

    private Song saveSong() {
        return repository.saveAndFlush(new Song("Original Song", "Original Artist", "Demo", 200));
    }
}
