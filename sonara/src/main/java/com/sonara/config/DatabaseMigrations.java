package com.sonara.config;

import org.flywaydb.core.Flyway;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;

/** Never silently baseline an unknown populated database. No automatic clean or repair. */
@Configuration
public class DatabaseMigrations {
    @Bean
    FlywayMigrationStrategy guardedMigrations(@Value("${sonara.database.adopt-legacy:false}") boolean adopt) {
        return flyway -> migrate(flyway, adopt);
    }

    public static void migrate(Flyway flyway, boolean adopt) {
        try (Connection connection = flyway.getConfiguration().getDataSource().getConnection()) {
            String schema = flyway.getConfiguration().getDefaultSchema();
            if (schema == null) schema = connection.getSchema();
            Set<String> tables = tables(connection.getMetaData(), schema);
            if (!tables.isEmpty() && !tables.contains(flyway.getConfiguration().getTable())) {
                if (!adopt) {
                    throw new IllegalStateException("Existing database requires a backup and explicit SONARA_ADOPT_LEGACY=true; see docs/migrations.md");
                }
                verifyLegacy(connection.getMetaData(), schema, tables);
                // Version 0 lets V1 run without dropping/recreating existing tables or sequences.
                flyway.baseline();
            }
            flyway.migrate();
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not inspect the migration schema", exception);
        }
    }

    private record Column(String type, boolean nullable, Integer length, boolean identity) { }

    private static Column column(String type, boolean nullable) { return new Column(type, nullable, null, false); }
    private static Column text(boolean nullable, int length) { return new Column("varchar", nullable, length, false); }

    private static void verifyLegacy(DatabaseMetaData metadata, String schema, Set<String> tables) throws SQLException {
        if (!tables.equals(Set.of("song", "playlist", "playlist_song"))) unsupported();
        Column id = new Column("int8", false, null, true);
        checkColumns(metadata, schema, "song", Map.of("id", id, "title", text(true, 255),
                "artist", text(true, 255), "genre", text(true, 255), "duration_seconds", column("int4", true)));
        checkColumns(metadata, schema, "playlist", Map.of("id", id, "name", text(false, 120),
                "context", text(true, 500), "starts_on", column("date", true), "ends_on", column("date", true),
                "cover_preset", text(false, 32)));
        checkColumns(metadata, schema, "playlist_song", Map.of("id", id, "playlist_id", column("int8", false),
                "song_id", column("int8", false), "position", column("int4", false)));
        for (String table : tables) {
            Set<String> primary = new HashSet<>();
            try (ResultSet keys = metadata.getPrimaryKeys(null, schema, table)) {
                while (keys.next()) primary.add(keys.getString("COLUMN_NAME"));
            }
            if (!primary.equals(Set.of("id"))) unsupported();
        }
        Set<String> foreign = new HashSet<>();
        try (ResultSet keys = metadata.getImportedKeys(null, schema, "playlist_song")) {
            while (keys.next()) {
                int rule = keys.getInt("DELETE_RULE");
                if (rule != DatabaseMetaData.importedKeyNoAction && rule != DatabaseMetaData.importedKeyRestrict) unsupported();
                if (!schema.equals(keys.getString("PKTABLE_SCHEM"))) unsupported();
                foreign.add(keys.getString("FKCOLUMN_NAME") + ":" + keys.getString("PKTABLE_NAME") + ":" + keys.getString("PKCOLUMN_NAME"));
            }
        }
        if (!foreign.equals(Set.of("playlist_id:playlist:id", "song_id:song:id"))) unsupported();
        Map<String, Set<String>> unique = new HashMap<>();
        try (ResultSet indexes = metadata.getIndexInfo(null, schema, "playlist_song", true, false)) {
            while (indexes.next()) {
                String name = indexes.getString("INDEX_NAME");
                String column = indexes.getString("COLUMN_NAME");
                if (name != null && column != null) unique.computeIfAbsent(name, ignored -> new HashSet<>()).add(column);
            }
        }
        if (!unique.containsValue(Set.of("playlist_id", "song_id"))) unsupported();
    }

    private static void checkColumns(DatabaseMetaData metadata, String schema, String table,
                                     Map<String, Column> expected) throws SQLException {
        Map<String, Column> actual = new HashMap<>();
        try (ResultSet columns = metadata.getColumns(null, schema, table, null)) {
            while (columns.next()) {
                String type = columns.getString("TYPE_NAME");
                actual.put(columns.getString("COLUMN_NAME"), new Column(type,
                        columns.getInt("NULLABLE") == DatabaseMetaData.columnNullable,
                        type.equals("varchar") ? columns.getInt("COLUMN_SIZE") : null,
                        "YES".equals(columns.getString("IS_AUTOINCREMENT"))));
            }
        }
        if (!actual.equals(expected)) unsupported();
    }

    private static Set<String> tables(DatabaseMetaData metadata, String schema) throws SQLException {
        Set<String> names = new HashSet<>();
        try (ResultSet result = metadata.getTables(null, schema, "%", new String[]{"TABLE"})) {
            while (result.next()) names.add(result.getString("TABLE_NAME"));
        }
        return names;
    }

    private static void unsupported() {
        throw new IllegalStateException("Unsupported legacy schema; no baseline recorded. See docs/migrations.md before proceeding");
    }
}
