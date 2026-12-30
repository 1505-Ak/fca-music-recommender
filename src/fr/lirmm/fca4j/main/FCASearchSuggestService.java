package fr.lirmm.fca4j.main;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;

import org.json.*;
import org.springframework.stereotype.Service;
import javax.annotation.PostConstruct;

@Service
public class FCASearchSuggestService {

    private Map<String, Set<String>> songToAttributes = new HashMap<>();
    private Map<String, Set<String>> attributeToSongs = new HashMap<>();
    private List<Concept> concepts = new ArrayList<>();
    private Map<Integer, List<Integer>> conceptGraph = new HashMap<>();

    @PostConstruct
    public void init() throws IOException {
        loadConceptData("sub_lattice.json", "sub_graph.dot");
    }

    private void loadConceptData(String jsonPath, String dotPath) throws IOException {
        this.songToAttributes.clear();
        this.attributeToSongs.clear();
        this.concepts.clear();
        this.conceptGraph.clear();

        // 1) Parse sub_lattice.json
        String jsonContent = new String(Files.readAllBytes(Paths.get(jsonPath)));
        JSONObject jsonObject = new JSONObject(jsonContent);
        JSONArray conceptsJson = jsonObject.getJSONArray("concepts");

        for (int i = 0; i < conceptsJson.length(); i++) {
            JSONObject conceptObj = conceptsJson.getJSONObject(i);
            JSONArray objects = conceptObj.getJSONArray("objects");
            JSONObject attributes = conceptObj.getJSONObject("attributes");

            Set<String> objectSet = new HashSet<>();
            for (int j = 0; j < objects.length(); j++) {
                objectSet.add(objects.getString(j));
            }
            Set<String> attributeSet = new HashSet<>(attributes.keySet());

            Concept c = new Concept(i, objectSet, attributeSet);
            concepts.add(c);

            for (String song : objectSet) {
                songToAttributes.computeIfAbsent(song, k -> new HashSet<>())
                                .addAll(attributeSet);
            }
        }

        // 2) Build reverse map attribute->songs
        for (Map.Entry<String, Set<String>> entry : songToAttributes.entrySet()) {
            String song = entry.getKey();
            for (String attr : entry.getValue()) {
                attributeToSongs.computeIfAbsent(attr, k -> new HashSet<>()).add(song);
            }
        }

        // 3) Parse concept graph
        parseConceptGraph(dotPath);

        System.out.println("Loaded " + concepts.size() + " concepts from " + jsonPath);
        System.out.println("Parsed concept graph from " + dotPath);
    }

    private void parseConceptGraph(String dotPath) {
        try {
            List<String> lines = Files.readAllLines(Paths.get(dotPath));
            for (String line : lines) {
                line = line.trim();
                if (line.matches("\\d+ -> \\d+;")) {
                    String[] parts = line.split("->");
                    String left = parts[0].trim();
                    String right = parts[1].replace(";", "").trim();
                    int parent = Integer.parseInt(left);
                    int child = Integer.parseInt(right);
                    conceptGraph.computeIfAbsent(parent, k -> new ArrayList<>()).add(child);
                }
            }
        } catch (IOException e) {
            System.err.println("Could not parse dot file: " + e.getMessage());
        }
    }

    /**
     * Original search method - now calls the overload with overlap=50 by default
     */
    public List<String> search(String query) {
        return search(query, 50);
    }

    /**
     * NEW Overload: search with a user-specified Jaccard threshold (0-100 => 0.0-1.0)
     */
    public List<String> search(String query, int overlap) {
        if (query == null || query.isBlank()) {
            return Collections.emptyList();
        }
        // Convert overlap to a fraction
        double threshold = overlap / 100.0;

        query = query.toLowerCase();

        // 1) Find the "best match" among all songs
        String foundSong = findBestMatchingSong(query, "");
        if (foundSong == null) {
            return Collections.emptyList();
        }

        // 2) Rank all songs by Jaccard similarity to foundSong
        Set<String> foundAttrs = songToAttributes.getOrDefault(foundSong, Collections.emptySet());
        List<String> candidates = new ArrayList<>(songToAttributes.keySet());
        candidates.remove(foundSong);

        candidates.sort((s1, s2) -> {
            double sim1 = jaccardSimilarity(foundAttrs, songToAttributes.getOrDefault(s1, Collections.emptySet()));
            double sim2 = jaccardSimilarity(foundAttrs, songToAttributes.getOrDefault(s2, Collections.emptySet()));
            return Double.compare(sim2, sim1); // descending
        });

        // 3) Filter out songs whose Jaccard < threshold
        List<String> filtered = new ArrayList<>();
        for (String candidate : candidates) {
            double sim = jaccardSimilarity(foundAttrs, songToAttributes.getOrDefault(candidate, Collections.emptySet()));
            if (sim >= threshold) {
                filtered.add(candidate);
            }
        }

        // Optionally prepend the matched song at index 0
        List<String> results = new ArrayList<>();
        results.add(foundSong);
        results.addAll(filtered);

        // Return up to 10
        return results.stream().limit(10).collect(Collectors.toList());
    }

    /**
     * Recommend songs (exclude the original from final list).
     */
    public List<String> recommend(String query) {
        if (query == null || query.isBlank()) {
            return Collections.emptyList();
        }
        query = query.toLowerCase();

        String foundSong = findBestMatchingSong(query, "");
        if (foundSong == null) {
            return Collections.emptyList();
        }

        Set<String> baseAttrs = songToAttributes.getOrDefault(foundSong, Collections.emptySet());
        List<String> candidates = new ArrayList<>(songToAttributes.keySet());
        candidates.remove(foundSong);

        candidates.sort((s1, s2) -> {
            double sim1 = jaccardSimilarity(baseAttrs, songToAttributes.getOrDefault(s1, Collections.emptySet()));
            double sim2 = jaccardSimilarity(baseAttrs, songToAttributes.getOrDefault(s2, Collections.emptySet()));
            return Double.compare(sim2, sim1);
        });

        // top 10 recommendations
        return candidates.stream().limit(10).collect(Collectors.toList());
    }


    private String findBestMatchingSong(String query, String artist) {
        if (query == null || query.isBlank()) {
            return null;
        }
        
        String lowerQuery = query.toLowerCase();
        
        return songToAttributes.keySet().stream()
            .filter(songName -> songName.toLowerCase().contains(lowerQuery))
            .findFirst()
            .orElse(null);
    }

    /**
     * Jaccard similarity = |A ∩ B| / |A ∪ B|
     */
    private double jaccardSimilarity(Set<String> set1, Set<String> set2) {
        if (set1.isEmpty() && set2.isEmpty()) return 1.0;
        Set<String> intersection = new HashSet<>(set1);
        intersection.retainAll(set2);
        Set<String> union = new HashSet<>(set1);
        union.addAll(set2);
        if (union.isEmpty()) return 0.0;
        return (double) intersection.size() / union.size();
    }

    private static class Concept {
        int id;
        Set<String> objects;
        Set<String> attributes;
        Concept(int id, Set<String> objects, Set<String> attributes) {
            this.id = id;
            this.objects = objects;
            this.attributes = attributes;
        }
    }
}
