package fns.datura.sql;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.Executor;
import java.util.stream.Collectors;

public final class SQLite extends JdbcSQL
{
    public SQLite(final Path databaseFile)
    {
        super("jdbc:sqlite:" + databaseFile.toAbsolutePath().normalize() + "?busy_timeout=5000", "", "");
    }

    SQLite(final Path databaseFile, final Executor executor)
    {
        super("jdbc:sqlite:" + databaseFile.toAbsolutePath().normalize() + "?busy_timeout=5000", "", "", executor);
    }

    @Override
    public java.util.concurrent.CompletableFuture<Boolean> createTable(final String table, final String... columns)
    {
        final String[] sqliteColumns = Arrays.stream(columns)
            .map(SQLite::sqliteColumnDefinition)
            .toArray(String[]::new);
        return super.createTable(table, sqliteColumns);
    }

    @Override
    protected String upsertQuery(final String table, final String conflictColumn, final String[] columns)
    {
        final String columnList = quoteColumns(columns);
        final String placeholders = String.join(", ", java.util.Collections.nCopies(columns.length, "?"));
        final String updates = Arrays.stream(columns)
            .filter(column -> !column.equals(conflictColumn))
            .map(column -> "`" + column + "` = excluded.`" + column + "`")
            .collect(Collectors.joining(", "));
        if (updates.isEmpty())
            return "INSERT INTO `" + table + "` (" + columnList + ") VALUES (" + placeholders
                + ") ON CONFLICT (`" + conflictColumn + "`) DO NOTHING";
        return "INSERT INTO `" + table + "` (" + columnList + ") VALUES (" + placeholders
            + ") ON CONFLICT (`" + conflictColumn + "`) DO UPDATE SET " + updates;
    }

    private static String sqliteColumnDefinition(final String definition)
    {
        final String normalized = definition.toUpperCase(Locale.ROOT);
        if (normalized.contains("AUTO_INCREMENT"))
            return definition.replaceAll("(?i)BIGINT\\s+NOT NULL\\s+AUTO_INCREMENT\\s+PRIMARY KEY",
                                         "INTEGER PRIMARY KEY AUTOINCREMENT");
        return definition;
    }

    private static String quoteColumns(final String[] columns)
    {
        return Arrays.stream(columns)
            .map(column -> "`" + column + "`")
            .collect(Collectors.joining(", "));
    }
}
