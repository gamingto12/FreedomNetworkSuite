package fns.nexus.config;

import com.zaxxer.hikari.HikariConfig;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public record NexusConfig(String jdbcUrl, String username, String password)
{
    public static NexusConfig load(final Path dataDirectory) throws IOException
    {
        Files.createDirectories(dataDirectory);
        final Path file = dataDirectory.resolve("nexus.properties");
        if (Files.notExists(file))
        {
            try (InputStream defaults = NexusConfig.class.getResourceAsStream("/nexus.properties"))
            {
                if (defaults == null)
                    throw new IOException("Missing bundled Nexus configuration template.");
                Files.copy(defaults, file);
            }
            throw new IllegalStateException("Created " + file
                + "; configure the MySQL connection and restart Nexus.");
        }

        final Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(file))
        {
            properties.load(input);
        }

        final String jdbcUrl = required(properties, "database.url");
        if (!jdbcUrl.startsWith("jdbc:mysql://"))
            throw new IllegalArgumentException("database.url must use jdbc:mysql://.");
        return new NexusConfig(jdbcUrl,
            required(properties, "database.username"),
            properties.getProperty("database.password", ""));
    }

    public HikariConfig hikariConfig()
    {
        final HikariConfig config = new HikariConfig();
        config.setJdbcUrl(jdbcUrl);
        config.setUsername(username);
        config.setPassword(password);
        config.setPoolName("Nexus");
        config.setMaximumPoolSize(8);
        config.setConnectionTimeout(5_000);
        config.setValidationTimeout(3_000);
        config.setInitializationFailTimeout(-1);
        config.addDataSourceProperty("connectTimeout", "5000");
        config.addDataSourceProperty("socketTimeout", "10000");
        config.addDataSourceProperty("tcpKeepAlive", "true");
        return config;
    }

    private static String required(final Properties properties, final String key)
    {
        final String value = properties.getProperty(key);
        if (value == null || value.isBlank())
            throw new IllegalArgumentException("Missing required setting: " + key);
        return value.trim();
    }
}
