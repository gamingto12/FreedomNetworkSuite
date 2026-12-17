package fns.patchwork.provider;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ContextProviderTest
{
    private final ContextProvider provider = new ContextProvider();

    @Test
    void parsesLongValuesWithOrWithoutSuffix()
    {
        assertEquals(120L, provider.fromString("120", Long.class).orElseThrow());
        assertEquals(120L, provider.fromString("120L", Long.class).orElseThrow());
    }

    @Test
    void parsesFloatValuesWithOrWithoutSuffix()
    {
        assertEquals(1.25F, provider.fromString("1.25", Float.class).orElseThrow());
        assertEquals(1.25F, provider.fromString("1.25f", Float.class).orElseThrow());
    }

    @Test
    void rejectsMalformedNumericArguments()
    {
        assertTrue(provider.fromString("twelve", Long.class).isEmpty());
        assertTrue(provider.fromString("wide", Float.class).isEmpty());
    }
}
