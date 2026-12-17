package fns.datura.sql;

import fns.patchwork.base.Patchwork;
import fns.patchwork.base.Shortcuts;
import fns.patchwork.sql.SQL;
import fns.patchwork.sql.SQLResult;
import fns.patchwork.utils.container.Identity;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.regex.Pattern;

public class MySQL implements SQL
{
    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");

    private final String url;
    private final Properties credentials = new Properties();
    private final Executor executor;

    public MySQL(final String host, final int port, final String database)
    {
        this(host, port, database, "", "");
    }

    public MySQL(final String host, final int port, final String database,
                 final String username, final String password)
    {
        this.url = "jdbc:mysql://" + host + ":" + port + "/" + database
            + "?connectTimeout=5000&socketTimeout=10000&tcpKeepAlive=true";
        this.executor = Shortcuts.provideModule(Patchwork.class).getExecutor().getAsync();
        addCredentials(username, password);
    }

    public void addCredentials(final String username, final String password)
    {
        credentials.setProperty("user", username);
        credentials.setProperty("password", password);
    }

    @Override
    public CompletableFuture<PreparedStatement> prepareStatement(final String query, final Object... args)
    {
        return CompletableFuture.supplyAsync(() -> {
            try
            {
                final Connection connection = DriverManager.getConnection(url, credentials);
                try
                {
                    final PreparedStatement statement = connection.prepareStatement(query);
                    bind(statement, args);
                    return statement;
                }
                catch (SQLException failure)
                {
                    try
                    {
                        connection.close();
                    }
                    catch (SQLException closeFailure)
                    {
                        failure.addSuppressed(closeFailure);
                    }
                    throw failure;
                }
            }
            catch (SQLException failure)
            {
                throw new CompletionException("Failed to prepare database statement.", failure);
            }
        }, executor);
    }

    @Override
    public CompletableFuture<SQLResult> executeQuery(final String query, final Object... args)
    {
        return withStatement(query, args, statement -> {
            try (final var resultSet = statement.executeQuery())
            {
                return new SQLResult(resultSet);
            }
        });
    }

    @Override
    public CompletableFuture<Integer> executeUpdate(final String query, final Object... args)
    {
        return withStatement(query, args, PreparedStatement::executeUpdate);
    }

    public CompletableFuture<Long> executeInsert(final String query, final Object... args)
    {
        return CompletableFuture.supplyAsync(() -> {
            try (Connection connection = DriverManager.getConnection(url, credentials);
                 PreparedStatement statement = connection.prepareStatement(query, Statement.RETURN_GENERATED_KEYS))
            {
                bind(statement, args);
                if (statement.executeUpdate() == 0)
                    throw new SQLException("Insert did not create a row.");
                try (ResultSet keys = statement.getGeneratedKeys())
                {
                    if (!keys.next())
                        throw new SQLException("Insert did not return a generated key.");
                    return keys.getLong(1);
                }
            }
            catch (SQLException failure)
            {
                throw new CompletionException("Database insert failed: " + query, failure);
            }
        }, executor);
    }

    @Override
    public CompletableFuture<Boolean> execute(final String query, final Object... args)
    {
        return withStatement(query, args, PreparedStatement::execute);
    }

    @Override
    public CompletableFuture<Boolean> createTable(final String table, final String... columns)
    {
        requireIdentifier(table);
        if (columns.length == 0)
            throw new IllegalArgumentException("A table must have at least one column.");

        return executeUpdate("CREATE TABLE IF NOT EXISTS `" + table + "` (" + String.join(", ", columns) + ")")
            .thenApply(ignored -> true);
    }

    public CompletableFuture<SQLResult> getRow(final String table, final String column, final Identity identity)
    {
        requireIdentifier(table);
        requireIdentifier(column);
        return executeQuery("SELECT * FROM `" + table + "` WHERE `" + column + "` = ?", identity.getId());
    }

    public <T> CompletableFuture<T> getColumn(final String table, final String column, final String key,
                                              final Identity identity, final Class<T> type)
    {
        requireIdentifier(table);
        requireIdentifier(column);
        requireIdentifier(key);
        return executeQuery("SELECT `" + column + "` FROM `" + table + "` WHERE `" + key + "` = ?",
                            identity.getId())
            .thenApply(result -> result.hasNext() ? type.cast(result.getValue(1, column)) : null);
    }

    public CompletableFuture<Boolean> updateColumn(final String table, final String column, final Object value,
                                                   final String key, final Identity identity)
    {
        requireIdentifier(table);
        requireIdentifier(column);
        requireIdentifier(key);
        return executeUpdate("UPDATE `" + table + "` SET `" + column + "` = ? WHERE `" + key + "` = ?",
                             value, identity.getId())
            .thenApply(count -> count > 0);
    }

    public CompletableFuture<Boolean> deleteRow(final String table, final String key, final Identity identity)
    {
        requireIdentifier(table);
        requireIdentifier(key);
        return executeUpdate("DELETE FROM `" + table + "` WHERE `" + key + "` = ?", identity.getId())
            .thenApply(count -> count > 0);
    }

    public CompletableFuture<Boolean> insertRow(final String table, final Object... values)
    {
        requireIdentifier(table);
        if (values.length == 0)
            throw new IllegalArgumentException("At least one value is required.");
        final String placeholders = String.join(", ", java.util.Collections.nCopies(values.length, "?"));
        return executeUpdate("INSERT INTO `" + table + "` VALUES (" + placeholders + ")", values)
            .thenApply(count -> count > 0);
    }

    public CompletableFuture<Boolean> insertRow(final String table, final String[] columns, final Object... values)
    {
        requireIdentifier(table);
        if (columns.length == 0 || columns.length != values.length)
            throw new IllegalArgumentException("Column and value counts must match and cannot be empty.");
        Arrays.stream(columns).forEach(MySQL::requireIdentifier);
        final String names = Arrays.stream(columns)
                                   .map(name -> "`" + name + "`")
                                   .reduce((a, b) -> a + ", " + b)
                                   .orElseThrow();
        final String placeholders = String.join(", ", java.util.Collections.nCopies(values.length, "?"));
        return executeUpdate("INSERT INTO `" + table + "` (" + names + ") VALUES (" + placeholders + ")", values)
            .thenApply(count -> count > 0);
    }

    private <T> CompletableFuture<T> withStatement(final String query, final Object[] args,
                                                   final StatementOperation<T> operation)
    {
        return CompletableFuture.supplyAsync(() -> {
            try (Connection connection = DriverManager.getConnection(url, credentials);
                 PreparedStatement statement = connection.prepareStatement(query))
            {
                bind(statement, args);
                return operation.apply(statement);
            }
            catch (SQLException failure)
            {
                throw new CompletionException("Database operation failed: " + query, failure);
            }
        }, executor);
    }

    private static void bind(final PreparedStatement statement, final Object[] args) throws SQLException
    {
        for (int i = 0; i < args.length; i++)
            statement.setObject(i + 1, args[i]);
    }

    private static void requireIdentifier(final String identifier)
    {
        if (identifier == null || !IDENTIFIER.matcher(identifier).matches())
            throw new IllegalArgumentException("Invalid SQL identifier: " + identifier);
    }

    @FunctionalInterface
    private interface StatementOperation<T>
    {
        T apply(PreparedStatement statement) throws SQLException;
    }
}
