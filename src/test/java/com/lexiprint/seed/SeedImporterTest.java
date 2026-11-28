package com.lexiprint.seed;

import com.lexiprint.model.WordEntry;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SeedImporterTest {
    @Test
    void parsesAndFiltersApiJson() {
        String json = "[{'word':'big','meanings':["
                + "{'partOfSpeech':'noun','synonyms':['bigness'],'antonyms':[],'definitions':["
                + "{'definition':'Something sexual.'},{'definition':'(heading) x:'},{'definition':'A large one.'}]},"
                + "{'partOfSpeech':'adjective','synonyms':['large','big','busty'],'antonyms':['small'],"
                + "'definitions':[{'definition':'Of great size.','example':'A big house near the canal.'}]}]}]";
        WordEntry entry = new WordEntry("big");
        new SeedImporter(SeedImporter.blockedPattern(List.of("sex", "busty", "anal")))
                .parse(entry, json.replace('\'', '"'));
        // The adjective has an example, so it comes first; the blocked and heading senses are gone.
        assertEquals("Of great size.", entry.getMeanings().get(0).getDefinition());
        assertEquals(2, entry.getMeanings().size());
        // "big" itself and "busty" are removed; the noun block's synonyms go with its blocked sense.
        assertEquals(List.of("large"), entry.getSynonyms());
        assertEquals(List.of("small"), entry.getAntonyms());
    }
}
