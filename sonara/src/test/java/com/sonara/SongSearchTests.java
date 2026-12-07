package com.sonara;

import com.sonara.models.Song;
import com.sonara.models.SongRepository;
import com.sonara.support.PostgresIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class SongSearchTests extends PostgresIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired SongRepository repository;

    @BeforeEach
    @AfterEach
    void clearTestData() {
        repository.deleteAllInBatch();
    }

    @Test
    void matchesTitleOrArtistIgnoringCaseAndCombinesExactGenre() throws Exception {
        save("Night Drive", "Demo Trio", "Soul");
        save("Morning", "Night Band", "Rock");
        save("Other", "Other Artist", "Soulful");
        mvc.perform(get("/api/songs").param("q", " NIGHT "))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2))
                .andExpect(header().string("X-Total-Count", "2"));
        mvc.perform(get("/api/songs").param("q", "night").param("genre", " sOuL "))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Night Drive"));
        mvc.perform(get("/api/songs").param("genre", "SOUL"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/songs").param("q", "missing"))
                .andExpect(content().json("[]")).andExpect(header().string("X-Total-Count", "0"));
    }

    @Test
    void treatsSqlWildcardsAndEscapeCharacterAsLiteralText() throws Exception {
        save("100%_! Demo", "Artist", null);
        save("100XX Demo", "Artist", "Soul");
        for (String query : new String[]{"%", "_", "!", "%_!"}) {
            mvc.perform(get("/api/songs").param("q", query))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                    .andExpect(jsonPath("$[0].title").value("100%_! Demo"));
        }
    }

    @Test
    void pagesInIdOrderEvenWithDuplicateNamesAndReturnsEmptyBeyondLastPage() throws Exception {
        long first = save("Same", "Artist", "Soul");
        long second = save("Same", "Artist", "Soul");
        long third = save("Same", "Artist", "Soul");
        mvc.perform(get("/api/songs").param("size", "2"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(first))
                .andExpect(jsonPath("$[1].id").value(second))
                .andExpect(header().string("X-Total-Count", "3"))
                .andExpect(header().string("X-Total-Pages", "2"))
                .andExpect(header().string("X-Page", "0"));
        mvc.perform(get("/api/songs").param("size", "2").param("page", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(third));
        mvc.perform(get("/api/songs").param("size", "2").param("page", "2"))
                .andExpect(status().isOk()).andExpect(content().json("[]"))
                .andExpect(header().string("X-Total-Count", "3"));
    }

    @Test
    void defaultsToTwentyAndAcceptsMaximumSizeAndBlankFilters() throws Exception {
        for (int i = 0; i < 21; i++) save("Demo " + i, "Artist", null);
        mvc.perform(get("/api/songs").param("q", " ").param("genre", " "))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(20))
                .andExpect(header().string("X-Page-Size", "20"));
        mvc.perform(get("/api/songs").param("size", "100"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(21));
    }

    @ParameterizedTest
    @CsvSource({"page,-1", "page,1000001", "page,2147483648", "page,no", "page,1.5",
            "size,0", "size,-1", "size,101", "size,2147483648", "size,no"})
    void rejectsInvalidPaginationUsingSharedErrors(String field, String value) throws Exception {
        mvc.perform(get("/api/songs").param(field, value))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors." + field).isNotEmpty())
                .andExpect(jsonPath("$.trace").doesNotExist());
    }

    @Test
    void rejectsOverlongFilters() throws Exception {
        for (String field : new String[]{"q", "genre"}) {
            mvc.perform(get("/api/songs").param(field, "x".repeat(256)))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors." + field).isNotEmpty());
        }
    }

    private long save(String title, String artist, String genre) {
        return repository.saveAndFlush(new Song(title, artist, genre, 180)).getId();
    }
}
