package fns.datura.sql;

public final class MySQL extends JdbcSQL
{
    public MySQL(final String host, final int port, final String database)
    {
        this(host, port, database, "", "");
    }

    public MySQL(final String host, final int port, final String database,
                 final String username, final String password)
    {
        super("jdbc:mysql://" + host + ":" + port + "/" + database
            + "?connectTimeout=5000&socketTimeout=10000&tcpKeepAlive=true", username, password);
    }

    @Override
    protected String upsertQuery(final String table, final String conflictColumn, final String[] columns)
    {
        final String columnList = quoteColumns(columns);
        final String placeholders = String.join(", ", java.util.Collections.nCopies(columns.length, "?"));
        final String updates = java.util.Arrays.stream(columns)
            .filter(column -> !column.equals(conflictColumn))
            .map(column -> "`" + column + "` = VALUES(`" + column + "`)")
            .collect(java.util.stream.Collectors.joining(", "));
        if (updates.isEmpty())
            return "INSERT IGNORE INTO `" + table + "` (" + columnList + ") VALUES (" + placeholders + ")";
        return "INSERT INTO `" + table + "` (" + columnList + ") VALUES (" + placeholders
            + ") ON DUPLICATE KEY UPDATE " + updates;
    }

    private static String quoteColumns(final String[] columns)
    {
        return java.util.Arrays.stream(columns)
            .map(column -> "`" + column + "`")
            .collect(java.util.stream.Collectors.joining(", "));
    }
}
