package music;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@SpringBootApplication
@RestController
public class Search {

  public record Song(String title, String artist, SortedSet<String> tags) {}

  record Match(int id, Song song, double score, List<String> shared) {}

  record Concept(Set<String> intent, Set<Integer> extent) {}

  record Edge(int source, int target) {}

  record Graph(List<Concept> nodes, List<Edge> links) {}

  final List<Song> songs = new ArrayList<>();
  // Closed intents and their extents. An insertion contributes intersections
  // with the incoming intent, leaving unrelated extents untouched.
  final Map<Set<String>, Set<Integer>> concepts = new LinkedHashMap<>();
  final ObjectMapper mapper = new ObjectMapper();
  final Path file = Path.of(
    System.getProperty("catalogue", "catalogue.json")
  ).toAbsolutePath();

  public static void main(String[] args) {
    var app = new SpringApplication(Search.class);
    app.setDefaultProperties(
      Map.of("server.address", "127.0.0.1", "server.port", "8091")
    );
    app.run(args);
  }

  public Search() throws IOException {
    if (Files.exists(file)) {
      for (Song s : mapper.readValue(file.toFile(), Song[].class)) insert(s);
    } else {
      String[] sample = {
        "Believer|Imagine Dragons|rock,pop,alternative",
        "Thunder|Imagine Dragons|pop,electronic,alternative",
        "Radioactive|Imagine Dragons|rock,electronic,alternative",
        "Demons|Imagine Dragons|rock,pop,alternative",
        "On Top of the World|Imagine Dragons|pop,indie,rock",
        "Whatever It Takes|Imagine Dragons|rock,pop,electronic",
        "It's Time|Imagine Dragons|indie,rock,alternative",
        "I'm Free|The Soup Dragons|rock,indie,madchester,dance",
        "Divine Thing|The Soup Dragons|indie,rock,dance",
        "Mother Universe|The Soup Dragons|madchester,indie,rock",
        "Pleasure|The Soup Dragons|indie,alternative,rock",
        "Electric Blues|The Soup Dragons|rock,dance,electronic",
      };
      for (String row : sample) {
        var a = row.split("[|]");
        insert(new Song(a[0], a[1], new TreeSet<>(List.of(a[2].split(",")))));
      }
    }
  }

  void insert(Song s) {
    int id = songs.size();
    var changes = new LinkedHashMap<Set<String>, Set<Integer>>();
    for (var entry : concepts.entrySet()) {
      var intersection = new TreeSet<>(entry.getKey());
      intersection.retainAll(s.tags);
      if (!concepts.containsKey(intersection)) changes
        .computeIfAbsent(intersection, k -> new TreeSet<>())
        .addAll(entry.getValue());
    }
    concepts.putAll(changes);
    concepts.computeIfAbsent(s.tags, k -> new TreeSet<>());
    concepts.forEach((intent, extent) -> {
      if (s.tags.containsAll(intent)) extent.add(id);
    });
    songs.add(s);
  }

  @GetMapping("/api/songs")
  synchronized List<Song> catalogue() {
    return List.copyOf(songs);
  }

  @GetMapping("/api/search")
  synchronized List<Match> search(
    @RequestParam String query,
    @RequestParam(defaultValue = "30") int overlap
  ) {
    if (
      overlap < 0 || overlap > 100 || query.isBlank()
    ) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    String q = query.strip().toLowerCase(Locale.ROOT);
    int base = -1;
    for (int i = 0; i < songs.size(); i++) {
      Song s = songs.get(i);
      String label = (s.title + " · " + s.artist).toLowerCase(Locale.ROOT);
      if (label.equals(q) || s.title.equalsIgnoreCase(q)) {
        base = i;
        break;
      }
      if (base < 0 && label.contains(q)) base = i;
    }
    if (base < 0) return List.of();
    var tags = songs.get(base).tags;
    List<Match> results = new ArrayList<>();
    for (int i = 0; i < songs.size(); i++) {
      if (i == base) continue;
      Song s = songs.get(i);
      var shared = s.tags.stream().filter(tags::contains).toList();
      double score =
        (double) shared.size() / (tags.size() + s.tags.size() - shared.size());
      if (score * 100 >= overlap) results.add(new Match(i, s, score, shared));
    }
    results.sort(Comparator.comparingDouble(Match::score).reversed());
    results.add(0, new Match(base, songs.get(base), 1, List.copyOf(tags)));
    return results;
  }

  @PostMapping("/api/add")
  synchronized Song add(@RequestBody Song raw) throws IOException {
    String title = clean(raw.title),
      artist = clean(raw.artist);
    if (
      raw.tags == null || raw.tags.isEmpty() || raw.tags.size() > 11
    ) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    var tags = new TreeSet<String>();
    for (String tag : raw.tags) tags.add(clean(tag).toLowerCase(Locale.ROOT));
    for (Song s : songs)
      if (
        s.title.equalsIgnoreCase(title) && s.artist.equalsIgnoreCase(artist)
      ) throw new ResponseStatusException(HttpStatus.CONFLICT);
    Song song = new Song(title, artist, tags);
    var next = new ArrayList<>(songs);
    next.add(song);
    Path temp = Files.createTempFile(file.getParent(), "songs", ".tmp");
    try {
      mapper.writeValue(temp.toFile(), next);
      Files.move(
        temp,
        file,
        StandardCopyOption.ATOMIC_MOVE,
        StandardCopyOption.REPLACE_EXISTING
      );
    } finally {
      Files.deleteIfExists(temp);
    }
    insert(song);
    return song;
  }

  static String clean(String value) {
    if (
      value == null ||
      value.isBlank() ||
      value.length() > 100 ||
      value.contains(" · ")
    ) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    return value.strip();
  }

  @GetMapping("/api/lattice")
  synchronized Graph lattice() {
    // AOC-poset: object concepts and attribute concepts only.
    Set<Set<String>> keep = new LinkedHashSet<>();
    Map<String, Set<String>> attributes = new TreeMap<>();
    for (Song s : songs) {
      keep.add(s.tags);
      for (String tag : s.tags)
        attributes
          .computeIfAbsent(tag, k -> new TreeSet<>(s.tags))
          .retainAll(s.tags);
    }
    keep.addAll(attributes.values());
    var nodes = keep
      .stream()
      .sorted(Comparator.comparingInt(Set::size))
      .map(k -> new Concept(k, new TreeSet<>(concepts.get(k))))
      .toList();
    var links = new ArrayList<Edge>();
    for (int i = 0; i < nodes.size(); i++) {
      List<Set<String>> children = new ArrayList<>();
      for (int j = i + 1; j < nodes.size(); j++) {
        var candidate = nodes.get(j).intent;
        if (
          candidate.containsAll(nodes.get(i).intent) &&
          children.stream().noneMatch(candidate::containsAll)
        ) {
          children.add(candidate);
          links.add(new Edge(i, j));
        }
      }
    }
    return new Graph(nodes, links);
  }
}
