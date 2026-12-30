package music;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.web.server.ResponseStatusException;

class SearchTest {

  @Test
  void update(@TempDir Path dir) throws Exception {
    System.setProperty("catalogue", dir.resolve("db.json").toString());
    try {
      var app = new Search();
      assertEquals(2, app.search("believer", 100).size());
      assertTrue(app.search("unknown title", 0).isEmpty());
      var song = new Search.Song(
        "New Song",
        "Test",
        new TreeSet<>(List.of("Ambient", "rock"))
      );
      app.add(song);
      assertThrows(ResponseStatusException.class, () -> app.add(song));
      assertThrows(ResponseStatusException.class, () ->
        app.search("rock", 101)
      );
      assertEquals(13, new Search().catalogue().size());
      assertEquals(
        1,
        app
          .lattice()
          .nodes()
          .stream()
          .filter(c -> c.intent().contains("ambient"))
          .count()
      );
      for (var entry : app.concepts.entrySet()) {
        var expected = new TreeSet<Integer>();
        for (int i = 0; i < app.songs.size(); i++) if (
          app.songs.get(i).tags().containsAll(entry.getKey())
        ) expected.add(i);
        assertEquals(expected, entry.getValue());
      }
      for (var a : app.concepts.keySet())
        for (var b : app.concepts.keySet()) {
          var intersection = new TreeSet<>(a);
          intersection.retainAll(b);
          assertTrue(app.concepts.containsKey(intersection));
        }
    } finally {
      System.clearProperty("catalogue");
    }
  }
}
