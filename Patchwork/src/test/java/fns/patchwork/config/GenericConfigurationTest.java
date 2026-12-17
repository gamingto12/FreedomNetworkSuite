package fns.patchwork.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GenericConfigurationTest
{
    @Test
    void readsTypedListsFromJson(@TempDir final Path directory) throws IOException
    {
        final GenericConfig configuration = new GenericConfig(ConfigType.JSON, directory.toFile(),
            "settings.json");
        configuration.set("names", List.of("Alex", "Sam"));
        configuration.save();
        configuration.load();

        assertEquals(List.of("Alex", "Sam"), configuration.getStringList("names"));
        assertEquals(List.of("Alex", "Sam"), configuration.getCollection("names", String.class));
        assertThrows(UnsupportedOperationException.class, () -> configuration.getStringList("names").add("Taylor"));
    }

    @Test
    void returnsEmptyListWhenElementTypesDoNotMatch(@TempDir final Path directory) throws IOException
    {
        final GenericConfig configuration = new GenericConfig(ConfigType.JSON, directory.toFile(),
            "settings.json");
        configuration.set("values", List.of("one", 2));
        configuration.save();
        configuration.load();

        assertEquals(List.of(), configuration.getCollection("values", String.class));
    }

    @Test
    void parsesStringValuesIntoRequestedTypes(@TempDir final Path directory) throws IOException
    {
        final GenericConfig configuration = new GenericConfig(ConfigType.JSON, directory.toFile(), "settings.json");
        configuration.set("values", List.of("1", "2"));
        configuration.save();
        configuration.load();

        assertEquals(List.of(1, 2), configuration.getCollection("values", Integer.class));
    }
}
