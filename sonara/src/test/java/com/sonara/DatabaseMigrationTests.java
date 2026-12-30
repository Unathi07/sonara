package com.sonara;

import com.sonara.config.DatabaseMigrations;
import com.sonara.support.PostgresIntegrationTest;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.core.io.ClassPathResource;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

class DatabaseMigrationTests extends PostgresIntegrationTest {
    @Autowired DataSource dataSource;

    @Test
    void freshSchemaAndRestartUseVersionedSqlWithoutLosingRows() throws Exception {
        inSchema((flyway, jdbc) -> {
            DatabaseMigrations.migrate(flyway, false);
            fixture(jdbc);
            DatabaseMigrations.migrate(flyway, false);
            assertFixtures(jdbc);
            assertThat(jdbc.queryForObject("select count(*) from flyway_schema_history where version = '1' and success", Integer.class)).isEqualTo(1);
        });
    }

    @Test
    void explicitLegacyAdoptionPreservesSongsPlaylistsPositionsAndIdentitySequences() throws Exception {
        inSchema((flyway, jdbc) -> {
            legacy(flyway);
            fixture(jdbc);
            assertThatThrownBy(() -> DatabaseMigrations.migrate(flyway, false)).isInstanceOf(IllegalStateException.class);
            assertFixtures(jdbc);
            DatabaseMigrations.migrate(flyway, true);
            DatabaseMigrations.migrate(flyway, false);
            assertFixtures(jdbc);
            Long next = jdbc.queryForObject("insert into song(title) values ('Another fixture') returning id", Long.class);
            assertThat(next).isGreaterThan(1L);
            assertThat(jdbc.queryForObject("select count(*) from flyway_schema_history where type = 'BASELINE' and version = '0'", Integer.class)).isEqualTo(1);
        });
    }

    @Test
    void rejectsUnknownArtistSchemaBeforeRecordingBaseline() throws Exception {
        inSchema((flyway, jdbc) -> {
            legacy(flyway);
            fixture(jdbc);
            jdbc.execute("create table artists(id bigint primary key, name varchar(255))");
            assertThatThrownBy(() -> DatabaseMigrations.migrate(flyway, true)).isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Unsupported legacy schema");
            assertFixtures(jdbc);
            assertThat(flyway.info().applied()).isEmpty();
        });
    }

    @Test
    void rejectsIncompatibleColumnsAndMissingMembershipConstraint() throws Exception {
        inSchema((flyway, jdbc) -> {
            legacy(flyway);
            jdbc.execute("alter table song alter column title type varchar(100)");
            assertThatThrownBy(() -> DatabaseMigrations.migrate(flyway, true)).isInstanceOf(IllegalStateException.class);
            assertThat(flyway.info().applied()).isEmpty();
        });
        inSchema((flyway, jdbc) -> {
            legacy(flyway);
            jdbc.execute("alter table playlist_song drop constraint uk_playlist_song");
            assertThatThrownBy(() -> DatabaseMigrations.migrate(flyway, true)).isInstanceOf(IllegalStateException.class);
            assertThat(flyway.info().applied()).isEmpty();
        });
    }


    @Test
    void ownershipUpgradePreservesLegacyRowsAndRequiresExplicitOwnerAssignment() throws Exception {
        inSchema((flyway, jdbc) -> {
            DatabaseMigrations.migrate(flyway, false);
            fixture(jdbc);
            Flyway upgraded = Flyway.configure().dataSource(flyway.getConfiguration().getDataSource())
                    .schemas(flyway.getConfiguration().getDefaultSchema())
                    .defaultSchema(flyway.getConfiguration().getDefaultSchema()).baselineVersion("0").load();
            DatabaseMigrations.migrate(upgraded, false);
            assertFixtures(jdbc);
            assertThat(jdbc.queryForObject("select owner_id from song where id=1", Long.class)).isNull();
            assertThat(jdbc.queryForObject("select owner_id from playlist where id=1", Long.class)).isNull();
            assertThat(jdbc.queryForObject("select owner_id from playlist_song where song_id=1", Long.class)).isNull();
            assertThat(jdbc.queryForObject("select count(*) from app_user", Long.class)).isZero();
            jdbc.update("insert into app_user(email,password_hash) values ('selected@sonara.test','test-only-hash')");
            String assignment = java.nio.file.Files.readString(java.nio.file.Path.of("..", "scripts", "assign_legacy_owner.sql"));
            String sql = assignment.substring(assignment.indexOf("BEGIN;"));
            assertThatThrownBy(() -> jdbc.execute(sql.replace(":'owner_email'", "'missing@sonara.test'")))
                    .isInstanceOf(org.springframework.dao.DataAccessException.class);
            jdbc.execute("ROLLBACK");
            assertThat(jdbc.queryForObject("select owner_id from song where id=1", Long.class)).isNull();
            jdbc.execute(sql.replace(":'owner_email'", "'selected@sonara.test'"));
            assertThat(jdbc.queryForObject("select owner_id from song where id=1", Long.class)).isEqualTo(1L);
            assertThat(jdbc.queryForObject("select owner_id from playlist_song where song_id=1", Long.class)).isEqualTo(1L);
            DatabaseMigrations.migrate(upgraded, false);
            assertFixtures(jdbc);
        });
    }

    private void legacy(Flyway flyway) throws Exception {
        try (Connection connection = flyway.getConfiguration().getDataSource().getConnection()) {
            connection.setSchema(flyway.getConfiguration().getDefaultSchema());
            ScriptUtils.executeSqlScript(connection, new ClassPathResource("legacy-song-playlists.sql"));
        }
    }

    private void fixture(JdbcTemplate jdbc) {
        jdbc.update("insert into song(title, artist, duration_seconds) values ('Preserved fixture', 'Demo Artist', 180)");
        jdbc.update("insert into playlist(name, context, cover_preset) values ('Preserved collection', 'Fixture context', 'SAGE_LINES')");
        jdbc.update("insert into playlist_song(playlist_id, song_id, position) values (1,1,0)");
    }

    private void assertFixtures(JdbcTemplate jdbc) {
        assertThat(jdbc.queryForObject("select title from song where id=1", String.class)).isEqualTo("Preserved fixture");
        assertThat(jdbc.queryForObject("select context from playlist where id=1", String.class)).isEqualTo("Fixture context");
        assertThat(jdbc.queryForObject("select position from playlist_song where playlist_id=1 and song_id=1", Integer.class)).isZero();
    }

    @Test
    void journalUpgradePreservesHistoryAndOwnershipAcrossMigrationRestart() throws Exception {
        inSchema((flyway, jdbc) -> {
            var source = flyway.getConfiguration().getDataSource();
            var schema = flyway.getConfiguration().getDefaultSchema();
            var v2 = Flyway.configure().dataSource(source).schemas(schema).defaultSchema(schema).target("2").load();
            DatabaseMigrations.migrate(v2, false);
            jdbc.update("insert into app_user(email,password_hash) values ('journal-migration@sonara.test','fixture')");
            jdbc.update("insert into song(title,artist,duration_seconds,owner_id) values ('Migration fixture','Demo',180,1)");
            var latest = Flyway.configure().dataSource(source).schemas(schema).defaultSchema(schema).load();
            DatabaseMigrations.migrate(latest, false);
            jdbc.update("insert into journal_entry(owner_id,song_id,entry_date,rating,note,created_at,updated_at) values (1,1,DATE '2026-12-08',5,'Preserved fixture',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)");
            DatabaseMigrations.migrate(latest, false);
            assertThat(jdbc.queryForObject("select note from journal_entry", String.class)).isEqualTo("Preserved fixture");
            assertThat(jdbc.queryForObject("select owner_id from journal_entry", Long.class)).isEqualTo(1L);
            assertThat(jdbc.queryForObject("select count(*) from flyway_schema_history where version='3' and success", Integer.class)).isEqualTo(1);
        });
    }

    @Test
    void tagsUpgradePreservesEarlierReflectionsAndMembershipAcrossRestart() throws Exception {
        inSchema((flyway, jdbc) -> {
            var source = flyway.getConfiguration().getDataSource();
            var schema = flyway.getConfiguration().getDefaultSchema();
            var v3 = Flyway.configure().dataSource(source).schemas(schema).defaultSchema(schema).target("3").load();
            DatabaseMigrations.migrate(v3, false);
            jdbc.update("INSERT INTO app_user(email,password_hash) VALUES ('tags-migration@sonara.test','fixture')");
            jdbc.update("INSERT INTO song(title,artist,duration_seconds,owner_id) VALUES ('Migration fixture','Demo',180,1)");
            jdbc.update("INSERT INTO journal_entry(owner_id,song_id,entry_date,rating,note,created_at,updated_at) VALUES (1,1,DATE '2026-12-08',5,'Preserved reflection',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)");
            var latest = Flyway.configure().dataSource(source).schemas(schema).defaultSchema(schema).load();
            DatabaseMigrations.migrate(latest, false);
            assertThat(jdbc.queryForObject("SELECT note FROM journal_entry WHERE id=1", String.class)).isEqualTo("Preserved reflection");
            jdbc.update("INSERT INTO personal_tag(owner_id,name) VALUES (1,'Home')");
            jdbc.update("INSERT INTO journal_entry_tag(entry_id,tag_id,owner_id) VALUES (1,1,1)");
            DatabaseMigrations.migrate(latest, false);
            assertThat(jdbc.queryForObject("SELECT count(*) FROM journal_entry_tag", Long.class)).isEqualTo(1L);
            assertThat(jdbc.queryForObject("SELECT count(*) FROM flyway_schema_history WHERE version='4' AND success", Integer.class)).isEqualTo(1);
        });
    }

    private void inSchema(Check check) throws Exception {
        String schema = "migration_" + UUID.randomUUID().toString().replace("-", "");
        var pool = dataSource.unwrap(com.zaxxer.hikari.HikariDataSource.class);
        // Flyway changes search_path via SQL. Use a dedicated physical connection, never
        // return a per-schema migration test connection to the application pool.
        try (Connection connection = DriverManager.getConnection(pool.getJdbcUrl(), pool.getUsername(), pool.getPassword())) {
            connection.createStatement().execute("create schema " + schema);
            connection.setSchema(schema);
            var single = new org.springframework.jdbc.datasource.SingleConnectionDataSource(connection, true);
            var flyway = Flyway.configure().dataSource(single).schemas(schema).defaultSchema(schema)
                    .baselineVersion("0").target("1").cleanDisabled(true).load();
            try {
                check.run(flyway, new JdbcTemplate(single));
            } finally {
                connection.setSchema("public");
                // Generated isolated test schema only, never a developer database/schema.
                connection.createStatement().execute("drop schema " + schema + " cascade");
            }
        }
    }

    @FunctionalInterface
    private interface Check { void run(Flyway flyway, JdbcTemplate jdbc) throws Exception; }
}
